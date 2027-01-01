package com.sira.loupe.ui.viewer.crop

import kotlin.math.abs

/**
 * A crop of a video: the size asked for, before a tilt cuts some off, and its middle, in the
 * units of [CropPose]. It holds from [fromMs] until the next area starts.
 */
data class CropArea(val fromMs: Long, val width: Float, val height: Float, val x: Float, val y: Float)

/** When crop areas may start: never too close to another start or to the end of the video. */
object CropTimes {
    /** The least time between two starts, and between a start and the end. */
    const val MIN_GAP_MS = 100L

    /** True if a start at [timeMs] keeps [MIN_GAP_MS] from every start and from the end. */
    fun canAdd(startsMs: List<Long>, timeMs: Long, durationMs: Long): Boolean =
        startsMs.all { abs(it - timeMs) >= MIN_GAP_MS } && durationMs - timeMs >= MIN_GAP_MS

    /** The nearest start if it is within [reachMs] of [timeMs], otherwise [timeMs]. */
    fun snap(startsMs: List<Long>, timeMs: Long, reachMs: Long): Long {
        val nearest = startsMs.minByOrNull { abs(it - timeMs) } ?: return timeMs
        return if (abs(nearest - timeMs) <= reachMs) nearest else timeMs
    }
}
