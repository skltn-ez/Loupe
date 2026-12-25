package com.sira.loupe.ui.player

import kotlin.math.abs
import kotlin.math.hypot

/** Pure playback and gesture rules, kept free of Android types for unit tests. */
object PlaybackMath {

    /** Speed while a finger is held on a playing video. */
    const val HOLD_SPEED = 2f

    const val SKIP_MS = 10_000L

    private val speeds = listOf(1f, 1.5f, 2f, 0.5f)

    /** Speed button cycle: 1x -> 1.5x -> 2x -> 0.5x -> 1x. */
    fun nextSpeed(current: Float): Float = speeds[(speeds.indexOf(current) + 1) % speeds.size]

    /** "1x", "1.5x" — no trailing ".0", same in every locale. */
    fun speedLabel(speed: Float): String =
        if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed}x"

    /** Position after skipping by [deltaMs], kept inside the video when its length is known. */
    fun skipTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
        val target = (positionMs + deltaMs).coerceAtLeast(0L)
        return if (durationMs > 0) target.coerceAtMost(durationMs) else target
    }

    enum class Drag { Undecided, Down, Up, Other }

    /** Only a clearly vertical drag on an unzoomed video moves it: down to close, up to minimize. */
    fun classifyDrag(dx: Float, dy: Float, slop: Float, zoomed: Boolean): Drag = when {
        hypot(dx, dy) <= slop -> Drag.Undecided
        !zoomed && abs(dy) > 2f * abs(dx) -> if (dy > 0f) Drag.Down else Drag.Up
        else -> Drag.Other
    }

    /**
     * Released far enough, or flicked onwards; a flick back always cancels. Distance and
     * [velocity] count in the direction of the drag.
     */
    fun isSwipeDone(
        dragPx: Float,
        velocity: Float,
        distancePx: Float,
        flingVelocity: Float,
    ): Boolean = when {
        velocity <= -flingVelocity -> false
        velocity >= flingVelocity -> true
        else -> dragPx >= distancePx
    }

    /** Miniplayer width to height: the video's own aspect with its long edge at [longEdge]. */
    fun miniSize(aspect: Float, longEdge: Float): Pair<Float, Float> {
        // Extreme strips would leave no room for the buttons; those get letterboxed instead.
        val a = aspect.coerceIn(0.5f, 2.2f)
        return if (a >= 1f) longEdge to longEdge / a else longEdge * a to longEdge
    }

    /** Nearest side edge for a miniplayer released at [x]. */
    fun snapX(x: Float, maxX: Float): Float = if (x < maxX / 2f) 0f else maxX
}
