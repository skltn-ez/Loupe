package com.sira.loupe.ui.player

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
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
        val frame = DragFrame(context, windows).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            addView(
                ComposeView(context).apply {
                    setContent {
                        val current by settings.settings.collectAsState()
                        LoupeTheme(current) { WindowVideo(playback, ::openLoupe, ::close) }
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
private fun WindowVideo(playback: PlaybackViewModel, onOpen: () -> Unit, onClose: () -> Unit) {
    val video = playback.current ?: return
    val view = LocalView.current
    val isPlaying = playback.isPlaying
    SideEffect { view.keepScreenOn = isPlaying }
    val aspect = playback.shownAspect(video)
    val (width, height) = PlaybackMath.miniSize(aspect, LongEdge.value)
    Box(
        Modifier
            .size(width.dp, height.dp)
            .clip(MiniShape)
            .background(Color.Black)
            .border(1.dp, Color.White.copy(alpha = 0.09f), MiniShape)
            .clickable(onClickLabel = "Open Loupe", onClick = onOpen),
    ) {
        // The next video lets go of this view, so it gets one of its own.
        key(video.contentUri) {
            MiniVideoContent(aspect, playback, holdsVideo = { true }, onClose = onClose)
        }
    }
}

/** Moves its window with the finger. Fingers that stay put go to the buttons inside. */
private class DragFrame(
    context: Context,
    private val windows: WindowManager,
) : FrameLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val margin = (12 * resources.displayMetrics.density).toInt()
    private var fingerX = 0f
    private var fingerY = 0f
    private var startX = 0
    private var startY = 0
    private var settling: ValueAnimator? = null

    val params = WindowManager.LayoutParams(
        WRAP_CONTENT,
        WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        // Bottom right, until its size is known.
        x = Int.MAX_VALUE / 4
        y = Int.MAX_VALUE / 4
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

    private fun moveTo(x: Int, y: Int) {
        params.x = x.coerceIn(margin, roomX())
        params.y = y.coerceIn(margin, roomY())
        if (isAttachedToWindow) windows.updateViewLayout(this, params)
    }

    /** To the nearest side. */
    private fun settle() {
        val from = params.x
        val to = PlaybackMath.snapX((from - margin).toFloat(), (roomX() - margin).toFloat())
            .toInt() + margin
        settling = ValueAnimator.ofInt(from, to).apply {
            duration = SETTLE_MS
            addUpdateListener { moveTo(it.animatedValue as Int, params.y) }
            start()
        }
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                settling?.cancel()
                fingerX = event.rawX
                fingerY = event.rawY
                startX = params.x
                startY = params.y
            }
            MotionEvent.ACTION_MOVE ->
                return hypot(event.rawX - fingerX, event.rawY - fingerY) > slop
        }
        return false
    }

    // Taps belong to the video and its buttons.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> moveTo(
                startX + (event.rawX - fingerX).toInt(),
                startY + (event.rawY - fingerY).toInt(),
            )
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> settle()
        }
        return true
    }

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
        moveTo(params.x, params.y)
        settle()
    }

    override fun onDetachedFromWindow() {
        settling?.cancel()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val SETTLE_MS = 220L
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
