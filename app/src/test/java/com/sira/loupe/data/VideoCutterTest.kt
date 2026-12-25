package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoCutterTest {

    private fun check(part: VideoCutter.Part, l: Float, r: Float, b: Float, t: Float) {
        assertEquals("left", l, part.left, 0.001f)
        assertEquals("right", r, part.right, 0.001f)
        assertEquals("bottom", b, part.bottom, 0.001f)
        assertEquals("top", t, part.top, 0.001f)
    }

    @Test
    fun `the whole picture is everything, turned or not`() {
        check(VideoCutter.partOf(PhotoCut(200, 100, 100f, 50f, 0f), 200f, 100f), -1f, 1f, -1f, 1f)
        check(VideoCutter.partOf(PhotoCut(100, 200, 100f, 50f, 90f), 200f, 100f), -1f, 1f, -1f, 1f)
    }

    @Test
    fun `the top left stays at the top left`() {
        val cut = PhotoCut(100, 50, 50f, 25f, 0f)
        check(VideoCutter.partOf(cut, 200f, 100f), -1f, 0f, 0f, 1f)
    }

    @Test
    fun `a turn to the left takes the top left to the bottom left`() {
        val cut = PhotoCut(50, 100, 50f, 25f, -90f)
        check(VideoCutter.partOf(cut, 200f, 100f), -1f, 0f, -1f, 0f)
    }

    @Test
    fun `a tilted crop stays in the middle of the larger bounds`() {
        // 100 by 100 at 45 degrees needs 141.4 by 141.4.
        val cut = PhotoCut(50, 50, 50f, 50f, 45f)
        check(VideoCutter.partOf(cut, 100f, 100f), -0.3536f, 0.3536f, -0.3536f, 0.3536f)
    }

    @Test
    fun `sides become even and never vanish`() {
        assertEquals(1080, VideoCutter.evenSide(1081))
        assertEquals(1080, VideoCutter.evenSide(1080))
        assertEquals(2, VideoCutter.evenSide(1))
    }

    @Test
    fun `a smaller picture gets a smaller share of the bitrate`() {
        assertEquals(10_000_000, VideoCutter.copyBitrate(16_000_000, 0.5f))
        assertEquals(1_000_000, VideoCutter.copyBitrate(2_000_000, 0.1f))
    }
}
