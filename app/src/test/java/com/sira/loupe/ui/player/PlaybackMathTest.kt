package com.sira.loupe.ui.player

import com.sira.loupe.ui.player.PlaybackMath.Drag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackMathTest {

    @Test
    fun `speed button visits every speed and returns to normal`() {
        val seen = generateSequence(1f) { PlaybackMath.nextSpeed(it) }.take(5).toList()
        assertEquals(listOf(1f, 1.5f, 2f, 0.5f, 1f), seen)
    }

    @Test
    fun `speed labels drop the trailing zero`() {
        assertEquals("1x", PlaybackMath.speedLabel(1f))
        assertEquals("1.5x", PlaybackMath.speedLabel(1.5f))
        assertEquals("0.5x", PlaybackMath.speedLabel(0.5f))
    }

    @Test
    fun `skip stays inside the video`() {
        assertEquals(15_000L, PlaybackMath.skipTarget(5_000, 10_000, 60_000))
        assertEquals(0L, PlaybackMath.skipTarget(5_000, -10_000, 60_000))
        assertEquals(60_000L, PlaybackMath.skipTarget(55_000, 10_000, 60_000))
    }

    @Test
    fun `skip with unknown duration only clamps at the start`() {
        val unknown = Long.MIN_VALUE + 1 // C.TIME_UNSET
        assertEquals(15_000L, PlaybackMath.skipTarget(5_000, 10_000, unknown))
        assertEquals(0L, PlaybackMath.skipTarget(5_000, -10_000, unknown))
    }

    @Test
    fun `only a clearly vertical unzoomed drag moves the video`() {
        assertEquals(Drag.Undecided, PlaybackMath.classifyDrag(2f, 5f, 18f, zoomed = false))
        assertEquals(Drag.Down, PlaybackMath.classifyDrag(3f, 30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(3f, 30f, 18f, zoomed = true))
        assertEquals(Drag.Up, PlaybackMath.classifyDrag(3f, -30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(3f, -30f, 18f, zoomed = true))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(25f, -30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(25f, 30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(30f, 2f, 18f, zoomed = false))
    }

    @Test
    fun `a swipe counts by distance or a flick onwards`() {
        assertTrue(PlaybackMath.isSwipeDone(300f, 0f, 240f, 1600f))
        assertFalse(PlaybackMath.isSwipeDone(100f, 0f, 240f, 1600f))
        assertTrue(PlaybackMath.isSwipeDone(100f, 2000f, 240f, 1600f))
        assertFalse(PlaybackMath.isSwipeDone(300f, -2000f, 240f, 1600f))
    }

    @Test
    fun `miniplayer keeps the video's shape`() {
        val (w, h) = PlaybackMath.miniSize(16f / 9f, 208f)
        assertEquals(208f, w, 0.01f)
        assertEquals(117f, h, 0.01f)
        val (pw, ph) = PlaybackMath.miniSize(9f / 16f, 208f)
        assertEquals(117f, pw, 0.01f)
        assertEquals(208f, ph, 0.01f)
    }

    @Test
    fun `miniplayer settles on the nearest side`() {
        assertEquals(0f, PlaybackMath.snapX(100f, 500f), 0f)
        assertEquals(500f, PlaybackMath.snapX(300f, 500f), 0f)
    }
}
