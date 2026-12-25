package com.sira.loupe.ui.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.player.PlaybackMath.Drag

private enum class Press { Tapped, Down, Up, Other }

/**
 * Hold for 2x, swipe down to close and up to minimize.
 *
 * Runs in the initial pass, ahead of the zoom and pager gestures, and consumes
 * nothing until one of its own gestures is certain. A press right after a tap is
 * left alone, because that is a double-tap zoom or a quick zoom.
 */
internal suspend fun PointerInputScope.detectVideoGestures(
    isZoomed: () -> Boolean,
    canBoost: () -> Boolean,
    onBoost: (Boolean) -> Unit,
    onDrag: (Float) -> Unit,
    canMinimize: () -> Boolean,
    /** [Drag.Down] or [Drag.Up] once swiped far enough, null if the video goes back. */
    onDragEnd: (swiped: Drag?) -> Unit,
) {
    var lastTapMs = Long.MIN_VALUE / 2
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val isSecondTap =
            down.uptimeMillis - lastTapMs < viewConfiguration.doubleTapTimeoutMillis
        lastTapMs = Long.MIN_VALUE / 2
        if (isSecondTap) return@awaitEachGesture

        // Null means the finger stayed put for the whole long-press timeout.
        val press = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            awaitPress(down, isZoomed, canMinimize) { lastTapMs = it }
        }
        when (press) {
            null -> if (canBoost()) {
                try {
                    onBoost(true)
                    consumeUntilUp(down.id) {}
                } finally {
                    onBoost(false)
                }
            }
            Press.Down, Press.Up -> {
                val direction = if (press == Press.Down) 1f else -1f
                val tracker = VelocityTracker()
                var dragged = 0f
                var finished = false
                try {
                    finished = consumeUntilUp(down.id) { change ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val moved = (change.position.y - down.position.y) * direction
                        dragged = (moved - viewConfiguration.touchSlop).coerceAtLeast(0f)
                        onDrag(dragged * direction)
                    }
                } finally {
                    val isDone = finished && PlaybackMath.isSwipeDone(
                        dragPx = dragged,
                        velocity = tracker.calculateVelocity().y * direction,
                        distancePx = 120.dp.toPx(),
                        flingVelocity = 800.dp.toPx(),
                    )
                    onDragEnd(
                        when {
                            !isDone -> null
                            press == Press.Down -> Drag.Down
                            else -> Drag.Up
                        },
                    )
                }
            }
            Press.Tapped, Press.Other -> Unit
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitPress(
    down: PointerInputChange,
    isZoomed: () -> Boolean,
    canMinimize: () -> Boolean,
    onTap: (uptimeMs: Long) -> Unit,
): Press {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: return Press.Other
        if (event.changes.size > 1) return Press.Other
        if (!change.pressed) {
            onTap(change.uptimeMillis)
            return Press.Tapped
        }
        val moved = change.position - down.position
        when (PlaybackMath.classifyDrag(moved.x, moved.y, viewConfiguration.touchSlop, isZoomed())) {
            Drag.Undecided -> Unit
            Drag.Down -> {
                change.consume()
                return Press.Down
            }
            Drag.Up -> {
                if (!canMinimize()) return Press.Other
                change.consume()
                return Press.Up
            }
            Drag.Other -> return Press.Other
        }
    }
}

/** Swallows the gesture until [id] lifts. False if the pointer was lost instead. */
private suspend fun AwaitPointerEventScope.consumeUntilUp(
    id: PointerId,
    onMove: (PointerInputChange) -> Unit,
): Boolean {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == id } ?: return false
        // A system-cancelled gesture arrives already consumed.
        val cancelled = change.isConsumed
        event.changes.forEach { it.consume() }
        if (!change.pressed) return !cancelled
        onMove(change)
    }
}
