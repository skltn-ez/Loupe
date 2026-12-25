package com.sira.loupe.ui.viewer.frame

import com.sira.loupe.data.FrameRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameMathTest {

    private val wide = 16f / 9f
    private val pageWidth = 1080f
    private val pageHeight = 2400f
    private val video = FrameMath.fitted(wide, pageWidth, pageHeight)

    private fun assertFrame(expected: FrameRect, actual: FrameRect) {
        assertEquals(expected.x, actual.x, 0.001f)
        assertEquals(expected.y, actual.y, 0.001f)
        assertEquals(expected.width, actual.width, 0.001f)
        assertEquals(expected.height, actual.height, 0.001f)
    }

    private fun assertInVideo(frame: FrameRect) {
        assertTrue("$frame", frame.x >= 0f && frame.y >= 0f)
        assertTrue("$frame", frame.width > 0f && frame.height > 0f)
        assertTrue("$frame", frame.x + frame.width <= 1.0001f)
        assertTrue("$frame", frame.y + frame.height <= 1.0001f)
    }

    @Test
    fun `fitted video touches two edges and is centered`() {
        assertEquals(Box4(0f, 896.25f, 1080f, 607.5f), video)
        assertEquals(Box4(300f, 0f, 400f, 800f), FrameMath.fitted(0.5f, 1000f, 800f))
    }

    @Test
    fun `poseFor centers the frame in the target and fits it inside`() {
        val target = Box4(40f, 200f, 1000f, 1200f)
        val frames = listOf(
            FrameRect(0.1f, 0.2f, 0.5f, 0.6f), // held by the target's width
            FrameRect(0.7f, 0f, 0.1f, 1f), // held by its height
        )
        for (frame in frames) {
            val pose = FrameMath.poseFor(frame, video, target)
            val shown = FrameMath.part(frame, FrameMath.posed(video, pose))
            assertEquals(target.centerX, shown.centerX, 0.1f)
            assertEquals(target.centerY, shown.centerY, 0.1f)
            assertTrue(shown.width <= target.width + 0.1f)
            assertTrue(shown.height <= target.height + 0.1f)
            assertTrue(
                shown.width >= target.width - 0.1f || shown.height >= target.height - 0.1f,
            )
        }
    }

    @Test
    fun `a frame that fills the page is what is visible on it`() {
        // Shaped like the page: 0.2025 * 16/9 / 0.8 = 1080 / 2400.
        val frame = FrameRect(0.3f, 0.1f, 0.2025f, 0.8f)
        val page = Box4(0f, 0f, pageWidth, pageHeight)
        val shown = FrameMath.posed(video, FrameMath.poseFor(frame, video, page))
        assertFrame(frame, FrameMath.visible(shown, pageWidth, pageHeight))
    }

    @Test
    fun `fitted pose changes nothing and shows the whole video`() {
        val shown = FrameMath.posed(video, Pose.Fitted)
        assertEquals(video, shown)
        assertFrame(FrameRect.Whole, FrameMath.visible(shown, pageWidth, pageHeight))
    }

    @Test
    fun `a video off the page counts as whole`() {
        val away = FrameMath.posed(video, Pose(1f, 5000f, 0f))
        assertEquals(FrameRect.Whole, FrameMath.visible(away, pageWidth, pageHeight))
        assertEquals(FrameRect.Whole, FrameMath.visible(Box4.Zero, pageWidth, pageHeight))
    }

    @Test
    fun `reshape gives the asked shape within the video`() {
        val frames = listOf(
            FrameRect.Whole,
            FrameRect(0.7f, 0.7f, 0.3f, 0.3f),
            FrameRect(0f, 0.4f, 1f, 0.2f),
            FrameRect(0.9f, 0f, 0.1f, 1f),
        )
        for (frame in frames) {
            for (shape in listOf(1f, 4f / 5f, 16f / 9f, 0.45f)) {
                val reshaped = FrameMath.reshape(frame, shape, wide)
                assertEquals(shape, FrameMath.shape(reshaped, wide), 0.001f)
                assertInVideo(reshaped)
            }
        }
    }

    @Test
    fun `reshape keeps the middle and the area where there is room`() {
        val reshaped = FrameMath.reshape(FrameRect(0.3f, 0.3f, 0.4f, 0.4f), 1f, wide)
        assertFrame(FrameRect(0.35f, 0.2333f, 0.3f, 0.5333f), reshaped)
    }

    @Test
    fun `zoom works around the middle`() {
        assertFrame(
            FrameRect(0.375f, 0.375f, 0.25f, 0.25f),
            FrameMath.zoom(FrameRect(0.25f, 0.25f, 0.5f, 0.5f), 2f),
        )
    }

    @Test
    fun `zoom stops at a sixth of the width and at the video's edges`() {
        assertEquals(1f / 6f, FrameMath.zoom(FrameRect.Whole, 100f).width, 0.001f)
        // Already closer than that: stays as it is.
        val close = FrameRect(0.4f, 0.4f, 0.1f, 0.1f)
        assertFrame(close, FrameMath.zoom(close, 2f))
        // Out until the width is used up, in the same shape.
        assertFrame(
            FrameRect(0f, 0.05f, 1f, 0.5f),
            FrameMath.zoom(FrameRect(0.4f, 0.2f, 0.4f, 0.2f), 0.01f),
        )
    }

    @Test
    fun `move goes against the drag and stops at the edges`() {
        val frame = FrameRect(0.25f, 0.25f, 0.5f, 0.5f)
        assertFrame(FrameRect(0.15f, 0.35f, 0.5f, 0.5f), FrameMath.move(frame, 0.1f, -0.1f))
        assertFrame(FrameRect(0f, 0.5f, 0.5f, 0.5f), FrameMath.move(frame, 5f, -5f))
    }

    @Test
    fun `overlap is the shared part`() {
        val a = FrameRect(0f, 0f, 0.5f, 0.5f)
        val b = FrameRect(0.25f, 0.25f, 0.5f, 0.5f)
        assertFrame(FrameRect(0.25f, 0.25f, 0.25f, 0.25f), FrameMath.overlap(a, b))
        assertFrame(b, FrameMath.overlap(FrameRect.Whole, b))
    }

    @Test
    fun `overlap falls back to the second frame when they are apart`() {
        val b = FrameRect(0.5f, 0.5f, 0.5f, 0.5f)
        assertEquals(b, FrameMath.overlap(FrameRect(0f, 0f, 0.25f, 0.25f), b))
    }

    @Test
    fun `a picture growing out of its tile keeps its shape`() {
        val tile = Box4(100f, 500f, 200f, 300f)
        val start = FrameMath.covering(1.5f, tile)
        assertEquals(300f, start.height, 0.01f)
        assertEquals(450f, start.width, 0.01f)
        assertEquals(tile.centerX, start.centerX, 0.01f)
        val end = FrameMath.fitted(1.5f, 1080f, 2400f)
        for (share in listOf(0f, 0.3f, 0.8f, 1f)) {
            val box = FrameMath.mix(start, end, share)
            assertEquals(1.5f, box.width / box.height, 0.001f)
        }
        assertEquals(end, FrameMath.mix(start, end, 1f))
    }
}
