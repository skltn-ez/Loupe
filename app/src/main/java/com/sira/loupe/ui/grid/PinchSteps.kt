package com.sira.loupe.ui.grid

/** Turns a pinch into steps through [choices], from the biggest photos to the smallest. */
class PinchSteps<T>(private val choices: List<T>) {

    private var zoom = 1f

    fun reset() {
        zoom = 1f
    }

    /**
     * Adds [change], the zoom since the last call. Returns the new choice once the fingers
     * have moved far enough from [current], else null. Spreading them gives bigger photos.
     */
    fun onZoom(change: Float, current: T): T? {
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
