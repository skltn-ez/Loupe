package com.sira.loupe.ui.grid

import com.sira.loupe.settings.PhotoSize
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.tanh

/**
 * How big photos are during a pinch, as a number: 0 is [PhotoSize.Small], 1 Medium, 2 Large,
 * and anything between is on the way from one to the next. Past the ends the grid only
 * stretches a little.
 */
object PinchLevel {

    private val sizes = PhotoSize.entries
    val last = sizes.lastIndex

    /** A finger movement counts as the next size from this share of the way on. */
    private const val COMMIT = 0.3f
    private const val STRETCH = 0.06f

    /** The row height photos have at [level]. */
    fun rowHeight(level: Float): Float {
        val i = floor(level).toInt().coerceIn(0, last - 1)
        val from = sizes[i].rowHeight
        return from + (sizes[i + 1].rowHeight - from) * (level - i)
    }

    /** The level after fingers that started at [start] have spread by [zoom]. */
    fun after(start: Float, zoom: Float): Float {
        val height = rowHeight(start) * zoom
        val i = (0 until last - 1).firstOrNull { height < sizes[it + 1].rowHeight } ?: (last - 1)
        val from = sizes[i].rowHeight
        return (i + (height - from) / (sizes[i + 1].rowHeight - from)).coerceIn(-1f, last + 1f)
    }

    /** The size to settle on when the fingers let go at [level], having started at [start]. */
    fun settle(start: Int, level: Float): Int {
        val moved = level - start
        val steps = floor(abs(moved) + 1f - COMMIT) * sign(moved)
        return (start + steps.toInt()).coerceIn(0, last)
    }

    /** How much the whole grid gives when pinched past the smallest or biggest size. */
    fun stretch(level: Float): Float {
        val beyond = level - level.coerceIn(0f, last.toFloat())
        return 1f + STRETCH * tanh(beyond)
    }
}
