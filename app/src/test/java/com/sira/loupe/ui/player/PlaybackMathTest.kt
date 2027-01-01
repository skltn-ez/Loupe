package com.sira.loupe.ui.player

import com.sira.loupe.ui.player.PlaybackMath.Drag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackMathTest {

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
    fun `only a clear unzoomed drag down moves the video`() {
        assertEquals(Drag.Undecided, PlaybackMath.classifyDrag(2f, 5f, 18f, zoomed = false))
        assertEquals(Drag.Down, PlaybackMath.classifyDrag(3f, 30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(3f, 30f, 18f, zoomed = true))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(3f, -30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(3f, -30f, 18f, zoomed = true))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(25f, -30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(25f, 30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(30f, 2f, 18f, zoomed = false))
    }

    @Test
    fun `a clear unzoomed drag up opens when allowed, otherwise stays other`() {
        assertEquals(Drag.Up, PlaybackMath.classifyDrag(3f, -30f, 18f, zoomed = false, canOpenUp = true))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(3f, -30f, 18f, zoomed = false))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(3f, -30f, 18f, zoomed = true, canOpenUp = true))
        assertEquals(Drag.Other, PlaybackMath.classifyDrag(25f, -30f, 18f, zoomed = false, canOpenUp = true))
        assertEquals(Drag.Undecided, PlaybackMath.classifyDrag(2f, -5f, 18f, zoomed = false, canOpenUp = true))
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
    fun `a resized miniplayer stays usable and inside its room`() {
        assertEquals(300f, PlaybackMath.limitEdge(16f / 9f, 300f, 360f, 600f), 0.01f)
        assertEquals(144f, PlaybackMath.limitEdge(16f / 9f, 20f, 360f, 600f), 0.01f)
        assertEquals(360f, PlaybackMath.limitEdge(16f / 9f, 900f, 360f, 600f), 0.01f)
        // Upright, the height runs out first.
        assertEquals(600f, PlaybackMath.limitEdge(9f / 16f, 900f, 360f, 600f), 0.01f)
        // Less room than the smallest size.
        assertEquals(100f, PlaybackMath.limitEdge(9f / 16f, 208f, 360f, 100f), 0.01f)
    }

    @Test
    fun `pulling a corner outwards enlarges, sideways slips do nothing`() {
        assertEquals(400f, PlaybackMath.pulledEdge(200f, 200f, 100f, 200f, 100f), 0.01f)
        assertEquals(100f, PlaybackMath.pulledEdge(200f, 200f, 100f, -100f, -50f), 0.01f)
        assertEquals(200f, PlaybackMath.pulledEdge(200f, 200f, 100f, 50f, -100f), 0.01f)
    }

    @Test
    fun `tapping resize grows to the largest size, then starts over`() {
        val sizes = generateSequence(208f) { PlaybackMath.nextEdge(it, 360f) }.take(4).toList()
        assertEquals(listOf(208f, 291.2f, 360f, 208f).map { it.toInt() }, sizes.map { it.toInt() })
    }

    @Test
    fun `thrown miniplayer carries on and stays in its room`() {
        assertEquals(100f, PlaybackMath.landing(100f, 0f, 500f), 0.01f)
        assertEquals(350f, PlaybackMath.landing(100f, 1000f, 500f), 0.01f)
        assertEquals(500f, PlaybackMath.landing(100f, 9000f, 500f), 0.01f)
        assertEquals(0f, PlaybackMath.landing(100f, -9000f, 500f), 0.01f)
        assertEquals(0f, PlaybackMath.landing(100f, 1000f, -5f), 0.01f)
    }
}
