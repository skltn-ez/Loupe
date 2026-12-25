package com.sira.loupe.ui.grid

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.sira.loupe.settings.PhotoSize
import com.sira.loupe.ui.theme.LocalSettings

/** Pinch the grid to change how big photos are, keeping the pinched photo in place. */
@Composable
fun Modifier.pinchToResize(mosaic: MosaicState, onPhotoSize: (PhotoSize) -> Unit): Modifier {
    val current by rememberUpdatedState(LocalSettings.current.photoSize)
    val change by rememberUpdatedState(onPhotoSize)
    return pointerInput(mosaic) {
        val steps = PinchSteps(PhotoSize.entries.reversed())
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            steps.reset()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } > 1) {
                    val size = steps.onZoom(event.calculateZoom(), current)
                    if (size != null) {
                        mosaic.keepInPlace(event.calculateCentroid())
                        change(size)
                    }
                    // Neither a scroll nor a tap.
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}
