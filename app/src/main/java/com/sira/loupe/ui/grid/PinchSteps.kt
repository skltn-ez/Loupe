package com.sira.loupe.ui.grid

/** Turns a pinch into steps through [choices], the possible numbers of photos per row. */
class PinchSteps(private val choices: List<Int>) {

    private var zoom = 1f

    fun reset() {
        zoom = 1f
    }

    /**
     * Adds [change], the zoom since the last call. Returns the new number per row once
     * the fingers have moved far enough from [current], else null. Spreading them gives
     * bigger photos, so fewer per row.
     */
    fun onZoom(change: Float, current: Int): Int? {
        zoom *= change
        val step = when {
            zoom >= STEP -> -1
            zoom <= 1f / STEP -> 1
            else -> return null
        }
        zoom = 1f
        return choices.getOrNull(choices.indexOf(current) + step)
    }

    private companion object {
        const val STEP = 1.3f
    }
}
