package com.sira.loupe.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.sira.loupe.settings.SettingsStore
import com.sira.loupe.ui.theme.LoupeTheme
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Loupe's own small video over other apps, which needs Android's permission for that. Unlike
 * picture-in-picture it has Loupe's buttons, so they can be held as well as tapped.
 */
class FloatingWindow(
    activity: Activity,
    private val playback: PlaybackViewModel,
    private val settings: SettingsStore,
    /** Its close button was tapped. */
    private val onClosed: () -> Unit,
) {
    private val context: Context = activity.applicationContext
        .createDisplayContext(activity.display)
        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    private val windows = context.getSystemService(WindowManager::class.java)
    private var shown: DragFrame? = null
    private var owner: WindowOwner? = null

    val isShown: Boolean get() = shown != null

    /** False if Android doesn't let it show. */
    fun show(): Boolean {
        if (shown != null) return true
        val owner = WindowOwner()
        val frame = DragFrame(context, windows, playback).apply frame@{
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            addView(
                ComposeView(context).apply {
                    setContent {
                        val current by settings.settings.collectAsState()
                        LoupeTheme(current) {
                            WindowVideo(playback, this@frame, ::openLoupe, ::close)
                        }
                    }
                },
            )
        }
        try {
            windows.addView(frame, frame.params)
        } catch (_: WindowManager.BadTokenException) {
            // The permission was just taken away.
            owner.end()
            return false
        }
        shown = frame
        this.owner = owner
        return true
    }

    fun hide() {
        shown?.let(windows::removeViewImmediate)
        shown = null
        owner?.end()
        owner = null
    }

    private fun close() {
        playback.closeOutside()
        hide()
        onClosed()
    }

    private fun openLoupe() {
        // The same intent as the launcher's, so that it returns to the open Loupe.
        context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.let(context::startActivity)
    }
}

@Composable
private fun WindowVideo(
    playback: PlaybackViewModel,
    frame: DragFrame,
    onOpen: () -> Unit,
    onClose: () -> Unit,
) {
    val video = playback.current ?: return
    val view = LocalView.current
    val isPlaying = playback.isPlaying
    SideEffect { view.keepScreenOn = isPlaying }
    val aspect = playback.shownAspect(video)
    // Another room once the phone turns.
    val configuration = LocalConfiguration.current
    val edge = remember(configuration, playback.miniEdge, aspect) { frame.limited(playback.miniEdge) }
    val (width, height) = PlaybackMath.miniSize(aspect, edge)
    Box(
        Modifier
            .size(width.dp, height.dp)
            .clip(MiniShape)
            .background(Color.Black)
            .border(1.dp, Color.White.copy(alpha = 0.09f), MiniShape)
            .clickable(
                onClickLabel = if (frame.buttons.areShown) "Open Loupe" else "Show buttons",
            ) {
                if (frame.buttons.areShown) onOpen() else frame.buttons.show()
            },
    ) {
        // The next video lets go of this view, so it gets one of its own.
        key(video.contentUri) {
            MiniVideoContent(
                aspect = aspect,
                edge = edge,
                isRight = frame.isRight,
                playback = playback,
                buttons = frame.buttons,
                holdsVideo = { true },
                onClose = onClose,
                onNextSize = {
                    playback.miniEdge = PlaybackMath.nextEdge(edge, frame.limited(Float.MAX_VALUE))
                    playback.saveMiniEdge()
                },
            )
        }
    }
}

/**
 * Moves its window with the finger, lets it be thrown, and resizes it by its free top corner or
 * with two fingers. Fingers that stay put go to the buttons inside.
 */
private class DragFrame(
    context: Context,
    private val windows: WindowManager,
    private val playback: PlaybackViewModel,
) : FrameLayout(context) {
    private enum class Drag { None, Move, Corner, Pinch, Over }

    private val density = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val margin = (12 * density).toInt()
    private val corner = 44 * density

    private var drag = Drag.None
    private var isTouched = false
    private var startsInCorner = false
    private var fingerX = 0f
    private var fingerY = 0f
    private var startX = 0
    private var startY = 0
    private var startEdge = 0f
    private var startWidth = 0
    private var startHeight = 0
    private var startSpread = 0f
    private val flights = CoroutineScope(AndroidUiDispatcher.Main)
    private var flight: Job? = null
    private var tracker: VelocityTracker? = null

    val buttons = MiniButtons()

    /** The side of the screen it is on. */
    var isRight by mutableStateOf(true)
        private set

    // Placed from the bottom of its own side, so that corner stays put when the size changes.
    val params = WindowManager.LayoutParams(
        WRAP_CONTENT,
        WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.BOTTOM or Gravity.RIGHT
        x = margin
        y = margin
    }

    private fun roomX() = (space().first - width - margin).coerceAtLeast(margin)
    private fun roomY() = (space().second - height - margin).coerceAtLeast(margin)

    /** The screen without the system bars. */
    private fun space(): Pair<Int, Int> {
        val metrics = windows.currentWindowMetrics
        val bars = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        return metrics.bounds.width() - bars.left - bars.right to
            metrics.bounds.height() - bars.top - bars.bottom
    }

    /** The long edge nearest to [edge] that fits this screen. */
    fun limited(edge: Float): Float {
        val aspect = playback.current?.let(playback::shownAspect) ?: return edge
        val (width, height) = space()
        return PlaybackMath.limitEdge(
            aspect,
            edge,
            roomWidth = (width - 2 * margin) / density,
            roomHeight = (height - 2 * margin) / density,
        )
    }

    /** [slack]: how far past the room it may go, for the bounce at the end of a flight. */
    private fun moveTo(x: Int, y: Int, slack: Int = 0) {
        val newX = x.coerceIn(margin - slack, roomX() + slack)
        val newY = y.coerceIn(margin - slack, roomY() + slack)
        if (newX == params.x && newY == params.y) return
        params.x = newX
        params.y = newY
        update()
    }

    private fun update() {
        if (isAttachedToWindow) windows.updateViewLayout(this, params)
    }

    /** Carries on at this speed, in pixels per second on the screen, and lands at a side. */
    @SuppressLint("RtlHardcoded")
    private fun fly(velocityX: Float = 0f, velocityY: Float = 0f) {
        flight?.cancel()
        // Away from its own side, the way its place is counted.
        var outward = velocityX * if (isRight) -1f else 1f
        val roomX = (roomX() - margin).toFloat()
        if (PlaybackMath.landing((params.x - margin).toFloat(), outward, roomX) > roomX / 2f) {
            isRight = !isRight
            outward = -outward
            params.gravity = Gravity.BOTTOM or if (isRight) Gravity.RIGHT else Gravity.LEFT
            params.x = space().first - width - params.x
            update()
        }
        val from = Offset(params.x.toFloat(), params.y.toFloat())
        val roomY = (roomY() - margin).toFloat()
        val to = Offset(
            margin.toFloat(),
            margin + PlaybackMath.landing(from.y - margin, -velocityY, roomY),
        )
        if (from == to) return
        flight = flights.launch {
            animate(
                typeConverter = Offset.VectorConverter,
                initialValue = from,
                targetValue = to,
                initialVelocity = Offset(outward, -velocityY),
                animationSpec = MiniFlight,
            ) { place, _ -> moveTo(place.x.roundToInt(), place.y.roundToInt(), margin) }
            // Back inside the normal limits, in case the screen changed during the flight.
            moveTo(params.x, params.y)
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            isTouched = true
            buttons.isTouched = true
        }
        track(event)
        val isHandled = super.dispatchTouchEvent(event)
        buttons.isMoving = drag == Drag.Move
        // Also after a tap, which may have caught it on its way to a side.
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            isTouched = false
            buttons.isTouched = false
            buttons.isMoving = false
            if (drag == Drag.Corner || drag == Drag.Pinch || drag == Drag.Over) {
                playback.saveMiniEdge()
            }
            val isThrown = drag == Drag.Move && event.actionMasked == MotionEvent.ACTION_UP
            drag = Drag.None
            moveTo(params.x, params.y)
            val speed = tracker?.takeIf { isThrown }?.apply { computeCurrentVelocity(1000) }
            fly(speed?.xVelocity ?: 0f, speed?.yVelocity ?: 0f)
            tracker?.recycle()
            tracker = null
        }
        return isHandled
    }

    /** Speed on the screen: inside the window, which moves along, the finger hardly moves. */
    private fun track(event: MotionEvent) {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            tracker?.recycle()
            tracker = VelocityTracker.obtain()
        }
        val onScreen = MotionEvent.obtain(event)
        onScreen.offsetLocation(event.rawX - event.x, event.rawY - event.y)
        tracker?.addMovement(onScreen)
        onScreen.recycle()
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                flight?.cancel()
                val fromSide = if (isRight) event.x else width - event.x
                startsInCorner = buttons.areShown && fromSide < corner && event.y < corner
                start(event)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                startPinch(event)
                return true
            }
            MotionEvent.ACTION_MOVE -> return isDragging(event)
        }
        return false
    }

    // Taps belong to the video and its buttons.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> startPinch(event)
            MotionEvent.ACTION_POINTER_UP -> drag = Drag.Over
            MotionEvent.ACTION_MOVE -> if (isDragging(event)) follow(event)
        }
        return true
    }

    private fun start(event: MotionEvent) {
        drag = Drag.None
        fingerX = event.rawX
        fingerY = event.rawY
        startX = params.x
        startY = params.y
        startWidth = width
        startHeight = height
        startEdge = limited(playback.miniEdge)
    }

    private fun startPinch(event: MotionEvent) {
        start(event)
        startSpread = spread(event)
        drag = Drag.Pinch
    }

    private fun isDragging(event: MotionEvent): Boolean {
        if (drag == Drag.None && hypot(event.rawX - fingerX, event.rawY - fingerY) > slop) {
            drag = if (startsInCorner) Drag.Corner else Drag.Move
        }
        return drag != Drag.None
    }

    private fun follow(event: MotionEvent) {
        // Away from its own side and up, the way its place is counted.
        val outX = (event.rawX - fingerX) * if (isRight) -1f else 1f
        val outY = fingerY - event.rawY
        when (drag) {
            Drag.Move -> moveTo(startX + outX.toInt(), startY + outY.toInt())
            Drag.Corner -> playback.miniEdge = limited(
                PlaybackMath.pulledEdge(
                    startEdge, startWidth.toFloat(), startHeight.toFloat(), outX, outY,
                ),
            )
            Drag.Pinch -> if (event.pointerCount > 1 && startSpread > 0f) {
                playback.miniEdge = limited(startEdge * spread(event) / startSpread)
            }
            Drag.None, Drag.Over -> {}
        }
    }

    /** How far the first two fingers are apart. On the screen, because the window changes. */
    private fun spread(event: MotionEvent): Float =
        hypot(event.getRawX(0) - event.getRawX(1), event.getRawY(0) - event.getRawY(1))

    // Another video can have another shape, and the phone can turn.
    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        post(::stayInside)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        post(::stayInside)
    }

    private fun stayInside() {
        // A running flight brings it inside by itself.
        if (flight?.isActive == true) return
        moveTo(params.x, params.y)
        if (!isTouched) fly()
    }

    override fun onDetachedFromWindow() {
        flights.cancel()
        super.onDetachedFromWindow()
    }
}

/** Compose needs these around it; an activity would bring them. */
private class WindowOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun end() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
