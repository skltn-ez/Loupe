package com.sira.loupe.ui.cleanup

import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeMathTest {

    private fun isKept(x: Float, velocity: Float = 0f) =
        SwipeMath.isKept(x, velocity, width = 1000f, minFlick = 500f)

    @Test
    fun `far enough right keeps and left deletes`() {
        assertEquals(true, isKept(250f))
        assertEquals(false, isKept(-250f))
    }

    @Test
    fun `a short pull goes back`() {
        assertEquals(null, isKept(249f))
        assertEquals(null, isKept(-249f))
        assertEquals(null, isKept(0f))
    }

    @Test
    fun `a flick decides early`() {
        assertEquals(true, isKept(40f, velocity = 500f))
        assertEquals(false, isKept(-40f, velocity = -500f))
    }

    @Test
    fun `a flick back takes it back however far it is`() {
        assertEquals(null, isKept(600f, velocity = -500f))
        assertEquals(null, isKept(-600f, velocity = 500f))
    }

    @Test
    fun `progress is full where letting go decides`() {
        assertEquals(0f, SwipeMath.progress(0f, 1000f), 0f)
        assertEquals(0.5f, SwipeMath.progress(-125f, 1000f), 0.001f)
        assertEquals(1f, SwipeMath.progress(900f, 1000f), 0f)
        assertEquals(0f, SwipeMath.progress(10f, 0f), 0f)
    }
}
