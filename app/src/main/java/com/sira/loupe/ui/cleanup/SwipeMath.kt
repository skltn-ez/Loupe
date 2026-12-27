package com.sira.loupe.ui.cleanup

import kotlin.math.abs

/** Where a swiped card goes: right to keep, left to delete. */
object SwipeMath {

    /** Share of the width after which letting go decides. */
    private const val FAR_ENOUGH = 0.25f

    /** How close a card at [x] is to being decided by letting go, from 0 to 1. */
    fun progress(x: Float, width: Float): Float =
        if (width <= 0f) 0f else (abs(x) / (width * FAR_ENOUGH)).coerceAtMost(1f)

    /**
     * Whether a card let go at [x] with [velocity] is kept, or null if it goes back to its place.
     * A flick decides early, and a flick back takes it back however far it is.
     */
    fun isKept(x: Float, velocity: Float, width: Float, minFlick: Float): Boolean? {
        val isRight = x > 0f
        return when {
            x == 0f -> null
            abs(velocity) >= minFlick -> isRight.takeIf { it == velocity > 0f }
            progress(x, width) >= 1f -> isRight
            else -> null
        }
    }
}
