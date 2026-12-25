package com.sira.loupe.ui.grid

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.sira.loupe.settings.LoupeSettings
import com.sira.loupe.ui.theme.LocalSettings

/** Pinch the grid to change how many photos fit in a row, keeping the pinched row in place. */
@Composable
fun Modifier.pinchToResize(
    gridState: LazyGridState,
    onPhotosPerRow: (Int) -> Unit,
): Modifier {
    val current by rememberUpdatedState(LocalSettings.current.photosPerRow)
    val change by rememberUpdatedState(onPhotosPerRow)
    return pointerInput(gridState) {
        val steps = PinchSteps(LoupeSettings.PHOTOS_PER_ROW)
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            steps.reset()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } > 1) {
                    val perRow = steps.onZoom(event.calculateZoom(), current)
                    if (perRow != null) {
                        val y = event.calculateCentroid().y
                        gridState.keepInPlace(y)
                        change(perRow)
                    }
                    // Neither a scroll nor a tap.
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}

/** Has the item at height [y] stay there in the next layout, whatever its new row. */
private fun LazyGridState.keepInPlace(y: Float) {
    val layout = layoutInfo
    val target = y + layout.viewportStartOffset
    val item = layout.visibleItemsInfo.lastOrNull { it.offset.y <= target } ?: return
    // At the very top, stay at the top.
    if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) return
    requestScrollToItem(item.index, -item.offset.y)
}
