package com.sira.loupe.ui.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinchStepsTest {

    private val steps = PinchSteps(listOf(2, 3, 4, 5))

    @Test
    fun `small movements add up to one step`() {
        assertNull(steps.onZoom(1.2f, current = 3))
        assertEquals(2, steps.onZoom(1.2f, current = 3))
        // Starts over after a step.
        assertNull(steps.onZoom(1.2f, current = 2))
    }

    @Test
    fun `pinching in fits more per row`() {
        assertEquals(4, steps.onZoom(0.7f, current = 3))
    }

    @Test
    fun `stops at both ends`() {
        assertNull(steps.onZoom(1.5f, current = 2))
        assertNull(steps.onZoom(0.5f, current = 5))
    }

    @Test
    fun `a new pinch forgets the last one`() {
        assertNull(steps.onZoom(1.2f, current = 3))
        steps.reset()
        assertNull(steps.onZoom(1.2f, current = 3))
    }
}
