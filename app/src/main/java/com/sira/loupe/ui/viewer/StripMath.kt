package com.sira.loupe.ui.viewer

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Where the small pictures of the viewer's strip go. Positions count pictures. */
object StripMath {
    /** How far a flick at [velocity] pictures a second carries on, in seconds of that speed. */
    private const val FLICK_SECONDS = 0.22f

    /** Which pictures are on screen when [halfCount] fit on each side of [position]. */
    fun window(position: Float, halfCount: Float, count: Int): IntRange {
        if (count <= 0) return IntRange.EMPTY
        val reach = ceil(halfCount).toInt() + 1
        val center = nearest(position, count)
        return (center - reach).coerceAtLeast(0)..(center + reach).coerceAtMost(count - 1)
    }

    fun nearest(position: Float, count: Int): Int =
        position.roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))

    /** The strip can be pulled no further than its first and last picture. */
    fun drag(position: Float, by: Float, count: Int): Float =
        (position + by).coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())

    /** The picture a flick ends on. */
    fun flickTarget(position: Float, velocity: Float, count: Int): Int =
        nearest(position + velocity * FLICK_SECONDS, count)

    /** 1 for the picture in the middle, falling to 0 one picture away from it. */
    fun growth(distance: Float): Float = (1f - abs(distance)).coerceAtLeast(0f)
}
