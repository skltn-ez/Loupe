package com.sira.loupe.ui.player

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** Pure playback and gesture rules, kept free of Android types for unit tests. */
object PlaybackMath {

    /** Speed while a finger is held on a playing video. */
    const val HOLD_SPEED = 2f

    const val SKIP_MS = 10_000L

    /** "1x", "1.5x" — no trailing ".0", same in every locale. */
    fun speedLabel(speed: Float): String =
        if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed}x"

    /** Position after skipping by [deltaMs], kept inside the video when its length is known. */
    fun skipTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
        val target = (positionMs + deltaMs).coerceAtLeast(0L)
        return if (durationMs > 0) target.coerceAtMost(durationMs) else target
    }

    enum class Drag { Undecided, Down, Up, Other }

    /**
     * A clear drag down on an unzoomed photo or video moves it, to close it. A clear drag up
     * is [Drag.Up] only when [canOpenUp] is set, otherwise it stays [Drag.Other].
     */
    fun classifyDrag(
        dx: Float,
        dy: Float,
        slop: Float,
        zoomed: Boolean,
        canOpenUp: Boolean = false,
    ): Drag = when {
        hypot(dx, dy) <= slop -> Drag.Undecided
        zoomed -> Drag.Other
        dy > 2f * abs(dx) -> Drag.Down
        canOpenUp && -dy > 2f * abs(dx) -> Drag.Up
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

    /** Long edge of a miniplayer nobody has resized, in dp. */
    const val MINI_EDGE = 208f
    private const val MIN_MINI_EDGE = 144f

    /** [edge], or the nearest long edge that keeps the miniplayer usable and inside its room. */
    fun limitEdge(aspect: Float, edge: Float, roomWidth: Float, roomHeight: Float): Float {
        val (width, height) = miniSize(aspect, 1f)
        val largest = min(roomWidth / width, roomHeight / height).coerceAtLeast(1f)
        return edge.coerceIn(min(MIN_MINI_EDGE, largest), largest)
    }

    /**
     * Long edge after pulling the corner of a [width] by [height] miniplayer by [outX], [outY],
     * both counted away from its middle. The shape stays, so only the diagonal part counts.
     */
    fun pulledEdge(edge: Float, width: Float, height: Float, outX: Float, outY: Float): Float {
        val diagonal = width * width + height * height
        return edge * (1f + (outX * width + outY * height) / diagonal).coerceAtLeast(0f)
    }

    /** How long a thrown miniplayer carries on at the speed it was let go with, in seconds. */
    private const val CARRY_S = 0.25f

    /** Where a miniplayer let go at [at] with [velocity] per second ends, between 0 and [room]. */
    fun landing(at: Float, velocity: Float, room: Float): Float =
        (at + velocity * CARRY_S).coerceIn(0f, room.coerceAtLeast(0f))

    /** Tapping the resize button: larger each time, then back to the normal size. */
    fun nextEdge(edge: Float, largest: Float): Float =
        if (edge >= largest * 0.98f) min(MINI_EDGE, largest) else min(edge * 1.4f, largest)
}
