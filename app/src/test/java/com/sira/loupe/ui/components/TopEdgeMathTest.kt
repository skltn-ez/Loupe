package com.sira.loupe.ui.components

import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TopEdgeMathTest {

    @Test
    fun `nothing fades at the top or when pulled past it`() {
        assertEquals(0f, TopEdgeMath.fade(0f, 56f), 0f)
        assertEquals(0f, TopEdgeMath.fade(-20f, 56f), 0f)
    }

    @Test
    fun `fully faded from the fade distance on`() {
        assertEquals(1f, TopEdgeMath.fade(56f, 56f), 0f)
        assertEquals(1f, TopEdgeMath.fade(Float.POSITIVE_INFINITY, 56f), 0f)
    }

    @Test
    fun `fade only grows while scrolling down`() {
        val steps = (0..56).map { TopEdgeMath.fade(it.toFloat(), 56f) }
        assertEquals(0.5f, steps[28], 0.001f)
        assertTrue(steps.zipWithNext().all { (a, b) -> b > a })
    }
}
