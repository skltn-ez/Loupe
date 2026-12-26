package com.sira.loupe.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sira.loupe.data.VideoCutter
import com.sira.loupe.settings.SettingsStore
import com.sira.loupe.ui.theme.LocalSettings

/**
 * The activity's one player. Follows the loop setting, keeps the screen on while
 * playing or saving a copy of a video, and pauses while the app is in the background.
 */
@Composable
fun rememberPlayback(settingsStore: SettingsStore): PlaybackViewModel {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val playback: PlaybackViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                PlaybackViewModel(
                    appContext = context.applicationContext,
                    onResized = { edge -> settingsStore.update { it.copy(miniEdge = edge) } },
                    settings = { settingsStore.settings.value },
                )
            }
        },
    )
    val settings = LocalSettings.current
    LaunchedEffect(settings.loop) { playback.applyLoop() }
    val view = LocalView.current
    val copying by VideoCutter.progress.collectAsStateWithLifecycle()
    // Android halts Loupe soon after the screen turns off, and a copy being saved with it.
    val needsScreen = playback.isPlaying || copying != null
    DisposableEffect(view, needsScreen) {
        view.keepScreenOn = needsScreen
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> playback.onAppStart()
                Lifecycle.Event.ON_STOP -> playback.onAppStop()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return playback
}
