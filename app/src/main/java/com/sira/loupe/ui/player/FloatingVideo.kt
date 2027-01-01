package com.sira.loupe.ui.player

import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.PowerManager
import android.provider.Settings
import android.util.Rational
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.sira.loupe.R
import com.sira.loupe.settings.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Where a video is on screen and its shape, for Android to float it from there. */
data class VideoPlace(val bounds: Rect, val aspect: Float)

/**
 * Lets a playing video float over other apps when Loupe is left, but only one in the
 * miniplayer: in Loupe's own [FloatingWindow] if Android allows that, otherwise in
 * picture-in-picture. A video in the full-screen viewer pauses instead.
 *
 * In picture-in-picture the miniplayer fills the window, and [content] keeps its size
 * below so that grids stay where they were.
 */
@Composable
fun FloatingVideoHost(
    playback: PlaybackViewModel,
    settings: SettingsStore,
    content: @Composable () -> Unit,
) {
    FloatingVideoEffects(playback, settings)
    val activity = LocalActivity.current
    val fills = playback.isFloating && playback.mini != null
    Box(Modifier.fillMaxSize()) {
        val full = remember { FullSize() }
        Box(
            Modifier.layout { measurable, constraints ->
                // The window can shrink before the rest of Loupe hears of it.
                val keeps = playback.mini != null &&
                    (fills || activity?.isInPictureInPictureMode == true)
                if (!keeps) full.constraints = constraints
                val placeable = measurable.measure(full.constraints ?: constraints)
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
            },
        ) { content() }
        if (fills) FloatingVideo(playback)
    }
}

private class FullSize {
    var constraints: Constraints? = null
}

@Composable
private fun FloatingVideo(playback: PlaybackViewModel) {
    val video = playback.current ?: return
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val aspect = playback.shownAspect(video)
        // The next video lets go of this view, so it gets one of its own.
        key(video.contentUri) {
            AndroidView(
                factory = { TextureView(it).also(playback.surface::attach) },
                onRelease = { playback.surface.detach(it) },
                modifier = Modifier.aspectRatio(aspect),
            )
        }
    }
}

@Composable
private fun FloatingVideoEffects(playback: PlaybackViewModel, settings: SettingsStore) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val scope = rememberCoroutineScope()
    val canFloat = remember(activity) {
        activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    // Can change in Android's settings while Loupe is away.
    var hasOwnWindow by remember { mutableStateOf(Settings.canDrawOverlays(activity)) }

    DisposableEffect(activity, playback) {
        val controls = MediaControls(activity.applicationContext, playback, scope)
        val window = FloatingWindow(activity, playback, settings, onClosed = controls::hide)
        val power = activity.getSystemService(PowerManager::class.java)
        val lock = activity.getSystemService(KeyguardManager::class.java)
        // Plain callbacks, because nothing recomposes once Loupe is stopped.
        fun update(isStarted: Boolean) {
            playback.isFloating = activity.isInPictureInPictureMode
            when {
                playback.isInWindow -> {}
                isStarted && playback.isFloating -> controls.show()
                else -> controls.hide()
            }
        }
        playback.onLeave = {
            val canShow = Settings.canDrawOverlays(activity) && !activity.isFinishing &&
                !activity.isChangingConfigurations && power.isInteractive && !lock.isKeyguardLocked
            // The window has to be there first: only then may the notification's service start.
            (canShow && window.show()).also { if (it) controls.show() }
        }
        playback.onReturn = {
            controls.hide()
            window.hide()
        }
        val screen = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (!playback.isInWindow) return
                // Nothing from the gallery shows on the lock screen.
                if (intent.action == Intent.ACTION_SCREEN_OFF) {
                    playback.pause()
                    controls.hide()
                } else if (window.isShown) {
                    controls.show()
                }
            }
        }
        val onMode = Consumer<PictureInPictureModeChangedInfo> { info ->
            playback.isFloating = info.isInPictureInPictureMode
            playback.isStartingToFloat = false
            val isStarted = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (isStarted && playback.isFloating) controls.show() else controls.hide()
        }
        val onLifecycle = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    hasOwnWindow = Settings.canDrawOverlays(activity)
                    update(isStarted = true)
                }
                Lifecycle.Event.ON_STOP -> update(isStarted = false)
                else -> {}
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (FloatingAction.entries.firstOrNull { it.id == intent.action }) {
                    FloatingAction.Back -> playback.skip(-PlaybackMath.SKIP_MS)
                    FloatingAction.Play -> playback.play()
                    FloatingAction.Pause -> playback.pause()
                    FloatingAction.Forward -> playback.skip(PlaybackMath.SKIP_MS)
                    FloatingAction.Next -> playback.step(1)
                    null -> {}
                }
            }
        }
        activity.addOnPictureInPictureModeChangedListener(onMode)
        activity.lifecycle.addObserver(onLifecycle)
        ContextCompat.registerReceiver(
            activity,
            receiver,
            IntentFilter().apply { FloatingAction.entries.forEach { addAction(it.id) } },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        ContextCompat.registerReceiver(
            activity,
            screen,
            IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            playback.onLeave = null
            playback.onReturn = null
            window.hide()
            activity.unregisterReceiver(screen)
            activity.removeOnPictureInPictureModeChangedListener(onMode)
            activity.lifecycle.removeObserver(onLifecycle)
            activity.unregisterReceiver(receiver)
            controls.hide()
        }
    }

    if (!canFloat) return
    LaunchedEffect(activity, playback) {
        snapshotFlow {
            FloatingState(
                wantsToPlay = playback.wantsToPlay,
                isMini = playback.mini != null,
                hasOwnWindow = hasOwnWindow,
                hasNext = playback.hasNext,
                place = playback.place,
                isFloating = playback.isFloating,
            )
        }.collectLatest { state ->
            // The miniplayer reports every step of a drag.
            if (!state.isFloating) delay(SETTLE_MS)
            activity.setPictureInPictureParams(state.params(activity))
        }
    }
}

private data class FloatingState(
    val wantsToPlay: Boolean,
    val isMini: Boolean,
    val hasOwnWindow: Boolean,
    val hasNext: Boolean,
    val place: VideoPlace?,
    val isFloating: Boolean,
) {
    fun params(activity: ComponentActivity): PictureInPictureParams =
        PictureInPictureParams.Builder()
            .setAutoEnterEnabled(wantsToPlay && isMini && !hasOwnWindow && place != null)
            .setSeamlessResizeEnabled(true)
            .setActions(
                FloatingAction.shown(activity.maxNumPictureInPictureActions, wantsToPlay, hasNext)
                    .map { it.remoteAction(activity) },
            )
            .apply {
                if (place != null) {
                    val aspect = place.aspect.coerceIn(MIN_ASPECT, MAX_ASPECT)
                    setAspectRatio(Rational((aspect * 10_000).toInt(), 10_000))
                    if (!isFloating) setSourceRectHint(place.bounds)
                }
            }
            .build()

    private companion object {
        // Android refuses anything narrower or wider than 2.39 to 1.
        const val MAX_ASPECT = 2.39f
        const val MIN_ASPECT = 0.4185f
    }
}

/** Buttons of the floating window. Android only reports taps on them, no long presses. */
internal enum class FloatingAction(val id: String, val label: String, @DrawableRes val icon: Int) {
    Back("com.sira.loupe.BACK", "Back 10 seconds", R.drawable.ic_back10),
    Play("com.sira.loupe.PLAY", "Play", R.drawable.ic_play),
    Pause("com.sira.loupe.PAUSE", "Pause", R.drawable.ic_pause),
    Forward("com.sira.loupe.FORWARD", "Forward 10 seconds", R.drawable.ic_forward10),
    Next("com.sira.loupe.NEXT", "Next video", R.drawable.ic_skip_next);

    fun remoteAction(context: Context) = RemoteAction(
        Icon.createWithResource(context, icon),
        label,
        label,
        PendingIntent.getBroadcast(
            context,
            ordinal,
            Intent(id).setPackage(context.packageName),
            PendingIntent.FLAG_IMMUTABLE,
        ),
    )

    companion object {
        /** Most phones have room for three; next is in the notification as well. */
        fun shown(room: Int, isPlaying: Boolean, hasNext: Boolean): List<FloatingAction> =
            listOfNotNull(Back, if (isPlaying) Pause else Play, Forward, Next.takeIf { hasNext })
                .take(room)
    }
}

private const val SETTLE_MS = 120L
