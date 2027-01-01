package com.sira.loupe.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalAccessibilityManager
import kotlinx.coroutines.delay

/** Whether a small video shows its buttons. They leave the picture alone soon after the last touch. */
@Stable
internal class MiniButtons {
    private var isOn by mutableStateOf(true)
    private var uses by mutableIntStateOf(0)

    /** A finger is on the video. */
    var isTouched by mutableStateOf(false)

    /** The video is being dragged, with nothing in the way of it. */
    var isMoving by mutableStateOf(false)

    val areShown: Boolean get() = isOn && !isMoving

    fun show() {
        isOn = true
        uses++
    }

    /** They stay while the video is paused, and under a finger that may be holding one. */
    @Composable
    fun HideSoon(isPlaying: Boolean) {
        val accessibility = LocalAccessibilityManager.current
        LaunchedEffect(uses, isTouched, isPlaying) {
            if (isTouched || !isPlaying) return@LaunchedEffect
            // Longer for people who asked Android for more time.
            delay(
                accessibility?.calculateRecommendedTimeoutMillis(
                    SHOWN_MS,
                    containsIcons = true,
                    containsControls = true,
                ) ?: SHOWN_MS,
            )
            isOn = false
        }
    }

    private companion object {
        const val SHOWN_MS = 2_000L
    }
}
