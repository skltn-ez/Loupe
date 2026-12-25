package com.sira.loupe.ui.selection

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

private val EdgeSize = 72.dp
private val ScrollPerSecond = 1400.dp

/**
 * Long-press an item to pick it, then drag to pick everything up to the finger.
 * Holding near the top or bottom scrolls on. [keyAt] is null for grid positions
 * that hold no item.
 */
@Composable
fun Modifier.dragToSelect(
    gridState: LazyGridState,
    selection: SelectionViewModel,
    keyAt: (position: Int) -> Long?,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentKeyAt by rememberUpdatedState(keyAt)
    val drag = remember(gridState, selection) { SelectionDrag(gridState, selection) }

    LaunchedEffect(drag, drag.scrollSpeed != 0f) {
        if (drag.scrollSpeed == 0f) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            gridState.scrollBy(drag.scrollSpeed * drag.maxScroll * (now - last) / 1e9f)
            last = now
            drag.selectUnderFinger(currentKeyAt)
        }
    }

    return pointerInput(drag) {
        drag.maxScroll = ScrollPerSecond.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!awaitHold(down)) return@awaitEachGesture
            if (!drag.start(down.position, currentKeyAt)) return@awaitEachGesture
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            try {
                while (true) {
                    // Taken before the cells and the scrolling see it, so letting go is no tap.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                    val finger = event.changes.firstOrNull { it.id == down.id }
                    if (finger == null || !finger.pressed) break
                    drag.moveTo(finger.position, EdgeSize.toPx(), currentKeyAt)
                }
            } finally {
                drag.end()
            }
        }
    }
}

/** True once [down] has been held in place with no other finger joining. */
private suspend fun AwaitPointerEventScope.awaitHold(down: PointerInputChange): Boolean =
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val event = awaitPointerEvent()
            val finger = event.changes.firstOrNull { it.id == down.id }
            if (finger == null || !finger.pressed || event.changes.size > 1 ||
                (finger.position - down.position).getDistance() > viewConfiguration.touchSlop
            ) {
                break
            }
        }
        false
    } ?: true

private class SelectionDrag(
    private val gridState: LazyGridState,
    private val selection: SelectionViewModel,
) {
    var scrollSpeed by mutableFloatStateOf(0f)
        private set
    var maxScroll = 0f

    private var before = emptySet<Long>()
    private var anchor = 0
    private var finger = Offset.Zero

    fun start(position: Offset, keyAt: (Int) -> Long?): Boolean {
        val index = positionAt(position)?.takeIf { keyAt(it) != null } ?: return false
        before = selection.keys
        anchor = index
        finger = position
        selectUnderFinger(keyAt)
        return true
    }

    fun moveTo(position: Offset, edge: Float, keyAt: (Int) -> Long?) {
        finger = position
        val layout = gridState.layoutInfo
        scrollSpeed = DragSelection.scrollSpeed(
            y = position.y,
            top = layout.beforeContentPadding.toFloat(),
            bottom = (layout.viewportSize.height - layout.afterContentPadding).toFloat(),
            edge = edge,
        )
        selectUnderFinger(keyAt)
    }

    fun selectUnderFinger(keyAt: (Int) -> Long?) {
        // Between two cells: keep what the last one picked.
        val current = positionAt(finger) ?: return
        selection.select(DragSelection.select(before, anchor, current, keyAt))
    }

    fun end() {
        scrollSpeed = 0f
    }

    private fun positionAt(position: Offset): Int? {
        val layout = gridState.layoutInfo
        // Cells are placed from below the top padding.
        val x = position.x
        val y = position.y + layout.viewportStartOffset
        return layout.visibleItemsInfo.firstOrNull {
            x >= it.offset.x && x < it.offset.x + it.size.width &&
                y >= it.offset.y && y < it.offset.y + it.size.height
        }?.index
    }
}
