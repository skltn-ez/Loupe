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
 * Swipe down to close, swipe up to open the details when [onSwipeUp] is set, and on a video
 * hold for 2x. Photos pass no boost, so that their long press stays free for text and QR codes.
 *
 * Runs in the initial pass, ahead of the zoom and pager gestures, and consumes
 * nothing until one of its own gestures is certain. A press right after a tap is
 * left alone, because that is a double-tap zoom or a quick zoom. A swipe up calls
 * [onSwipeUp] once, as soon as the finger has gone 32.dp up, and is never passed on.
 */
internal suspend fun PointerInputScope.detectViewerGestures(
    canClose: () -> Boolean,
    canBoost: () -> Boolean = { false },
    onBoost: (Boolean) -> Unit = {},
    /** Null means swipe up is not handled here. */
    onSwipeUp: (() -> Unit)? = null,
    onDrag: (Float) -> Unit,
    /** False if the photo or video goes back to its place. */
    onDragEnd: (isDone: Boolean) -> Unit,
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
            awaitPress(down, canClose, canOpenUp = onSwipeUp != null) { lastTapMs = it }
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
            Press.Down -> {
                val tracker = VelocityTracker()
                var dragged = 0f
                var finished = false
                try {
                    finished = consumeUntilUp(down.id) { change ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val moved = change.position.y - down.position.y
                        dragged = (moved - viewConfiguration.touchSlop).coerceAtLeast(0f)
                        onDrag(dragged)
                    }
                } finally {
                    val isDone = finished && PlaybackMath.isSwipeDone(
                        dragPx = dragged,
                        velocity = tracker.calculateVelocity().y,
                        distancePx = 120.dp.toPx(),
                        flingVelocity = 800.dp.toPx(),
                    )
                    onDragEnd(isDone)
                }
            }
            Press.Up -> {
                val openPx = 32.dp.toPx()
                var opened = false
                consumeUntilUp(down.id) { change ->
                    val up = down.position.y - change.position.y
                    // Once per gesture, without waiting for the finger to lift.
                    if (!opened && up >= openPx) {
                        opened = true
                        onSwipeUp?.invoke()
                    }
                }
            }
            Press.Tapped, Press.Other -> Unit
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitPress(
    down: PointerInputChange,
    canClose: () -> Boolean,
    canOpenUp: Boolean,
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
        val drag = PlaybackMath.classifyDrag(
            moved.x,
            moved.y,
            viewConfiguration.touchSlop,
            zoomed = !canClose(),
            canOpenUp = canOpenUp,
        )
        when (drag) {
            Drag.Undecided -> Unit
            Drag.Down -> {
                change.consume()
                return Press.Down
            }
            Drag.Up -> {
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
