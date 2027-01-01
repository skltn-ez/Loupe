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

    @Test
    fun `before the first start the first area is chosen`() {
        assertEquals(0, VideoCutter.indexAt(listOf(1000L, 5000L), 0L))
    }

    @Test
    fun `exactly on a start the area starting there is chosen`() {
        assertEquals(0, VideoCutter.indexAt(listOf(0L, 5000L), 0L))
        assertEquals(1, VideoCutter.indexAt(listOf(0L, 5000L), 5000L))
    }

    @Test
    fun `just before a start the area before it is still chosen`() {
        assertEquals(0, VideoCutter.indexAt(listOf(0L, 5000L), 4999L))
    }

    @Test
    fun `after the last start the last area is chosen`() {
        assertEquals(2, VideoCutter.indexAt(listOf(0L, 5000L, 9000L), 60_000L))
    }

    @Test
    fun `a single area is always the first`() {
        assertEquals(0, VideoCutter.indexAt(listOf(0L), 0L))
        assertEquals(0, VideoCutter.indexAt(listOf(0L), 12_345L))
    }

    @Test
    fun `the copy is sized to the cut with the most pixels, not the widest`() {
        val cuts = listOf(
            TimedCut(0, PhotoCut(400, 100, 0f, 0f, 0f)),
            TimedCut(1000, PhotoCut(300, 200, 0f, 0f, 0f)),
            TimedCut(2000, PhotoCut(200, 250, 0f, 0f, 0f)),
        )
        assertEquals(PhotoCut(300, 200, 0f, 0f, 0f), VideoCutter.largest(cuts))
    }
}
