package com.sira.loupe.ui.selection

import kotlin.math.max
import kotlin.math.min

/** Which items a drag across a grid picks. */
object DragSelection {

    /**
     * Everything from grid position [anchor] to [current], both included, on top of
     * [before], what was picked when the drag began. Dragging back lets go of items
     * again. [keyAt] is null for positions that hold no item, such as day headers.
     */
    fun select(
        before: Set<Long>,
        anchor: Int,
        current: Int,
        keyAt: (position: Int) -> Long?,
    ): Set<Long> =
        (min(anchor, current)..max(anchor, current)).mapNotNullTo(before.toHashSet(), keyAt)

    /**
     * How fast to scroll while a drag is held at [y], from -1 (up) to 1 (down). Zero
     * unless within [edge] of the [top] or [bottom] of the visible part.
     */
    fun scrollSpeed(y: Float, top: Float, bottom: Float, edge: Float): Float = when {
        y < top + edge -> -((top + edge - y) / edge).coerceAtMost(1f)
        y > bottom - edge -> ((y - (bottom - edge)) / edge).coerceAtMost(1f)
        else -> 0f
    }
}
