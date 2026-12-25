package com.sira.loupe.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StripMathTest {
    @Test
    fun windowReachesPastBothSidesOfTheScreen() {
        assertEquals(12..28, StripMath.window(20f, 6.2f, 100))
    }

    @Test
    fun windowStopsAtTheFirstAndLastPicture() {
        assertEquals(0..8, StripMath.window(0f, 6.2f, 100))
        assertEquals(91..99, StripMath.window(99f, 6.2f, 100))
        assertEquals(0..2, StripMath.window(1f, 6.2f, 3))
        assertTrue(StripMath.window(0f, 6.2f, 0).isEmpty())
    }

    @Test
    fun windowHoldsWhenTheListGetsShorter() {
        assertEquals(1..9, StripMath.window(14f, 6.2f, 10))
    }

    @Test
    fun dragStopsAtTheEnds() {
        assertEquals(4.5f, StripMath.drag(4f, 0.5f, 10), 0f)
        assertEquals(0f, StripMath.drag(1f, -3f, 10), 0f)
        assertEquals(9f, StripMath.drag(8f, 3f, 10), 0f)
        assertEquals(0f, StripMath.drag(0f, 3f, 0), 0f)
    }

    @Test
    fun flickCarriesOnAndASlowReleaseTakesTheNearest() {
        assertEquals(5, StripMath.flickTarget(5.4f, 0f, 100))
        assertEquals(16, StripMath.flickTarget(5f, 50f, 100))
        assertEquals(0, StripMath.flickTarget(5f, -200f, 100))
        assertEquals(99, StripMath.flickTarget(90f, 200f, 100))
    }

    @Test
    fun onlyThePictureInTheMiddleGrows() {
        assertEquals(1f, StripMath.growth(0f), 0f)
        assertEquals(0.5f, StripMath.growth(-0.5f), 0f)
        assertEquals(0f, StripMath.growth(1f), 0f)
        assertEquals(0f, StripMath.growth(-7f), 0f)
    }
}
