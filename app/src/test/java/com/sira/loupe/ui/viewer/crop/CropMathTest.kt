package com.sira.loupe.ui.viewer.crop

import com.sira.loupe.data.PhotoCut
import com.sira.loupe.ui.viewer.frame.Box4
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CropMathTest {
    private val math = CropMath(4000f, 3000f)
    private val box = Box4(100f, 200f, 800f, 1000f)
    private val whole = math.whole(box)

    /** Every corner of the frame lies on the photo. */
    private fun assertInside(pose: CropPose) {
        val angle = Math.toRadians(-pose.angle.toDouble())
        for (sideX in listOf(-1, 1)) for (sideY in listOf(-1, 1)) {
            val dx = sideX * pose.width / 2
            val dy = sideY * pose.height / 2
            val x = pose.x + dx * cos(angle) - dy * sin(angle)
            val y = pose.y + dx * sin(angle) + dy * cos(angle)
            assertTrue("$pose", abs(x) <= 2000 + 3 && abs(y) <= 1500 + 3)
        }
    }

    @Test
    fun `the whole photo fits in the box`() {
        assertEquals(Box4(100f, 400f, 800f, 600f), whole.frame)
        assertFalse(math.changes(whole))
    }

    @Test
    fun `straightening keeps the frame on the photo`() {
        for (tilt in -45..45) {
            val pose = math.fit(whole.copy(x = 700f, y = -400f, angle = tilt.toFloat()))
            assertInside(pose)
            assertEquals(4f / 3f, pose.width / pose.height, 0.001f)
        }
    }

    @Test
    fun `the photo follows the finger, turned or not`() {
        val small = whole.copy(width = 1000f, height = 1000f, scale = 0.5f)
        val level = math.pan(small, 50f, 20f)
        assertEquals(-100f, level.x, 0.01f)
        assertEquals(-40f, level.y, 0.01f)
        // Turned left, a step to the right on screen goes down the photo.
        val turned = math.pan(small.copy(angle = -90f), 50f, 0f)
        assertEquals(0f, turned.x, 0.01f)
        assertEquals(-100f, turned.y, 0.01f)
    }

    @Test
    fun `dragging stops at the edge of the photo`() {
        val pose = math.pan(whole.copy(width = 1000f, height = 1000f), 100_000f, 100_000f)
        assertEquals(-1500f, pose.x, 0.01f)
        assertEquals(-1000f, pose.y, 0.01f)
    }

    @Test
    fun `zooming has limits both ways`() {
        assertEquals(4000f, math.zoom(whole, 0.1f).width, 0.01f)
        var pose = whole
        repeat(50) { pose = math.zoom(pose, 2f) }
        assertEquals(150f, pose.height, 0.5f)
    }

    @Test
    fun `pulling a corner leaves the opposite one in place`() {
        val pose = math.pullCorner(whole, 1, 1, -200f, -100f, null, 60f)
        assertEquals(whole.frame.left, pose.frame.left, 0.01f)
        assertEquals(whole.frame.top, pose.frame.top, 0.01f)
        assertEquals(600f, pose.frame.width, 0.01f)
        assertEquals(500f, pose.frame.height, 0.01f)
        assertInside(pose)
    }

    @Test
    fun `a corner keeps the shape and stops at the photo's edge`() {
        val start = math.showIn(whole.copy(width = 1000f, height = 1000f, angle = 20f), box)
        val pose = math.pullCorner(start, -1, 1, -9000f, 9000f, 1f, 60f)
        assertEquals(1f, pose.width / pose.height, 0.001f)
        assertTrue(pose.width > 1500f)
        assertInside(pose)
        val tiny = math.pullCorner(start, -1, 1, 9000f, -9000f, 1f, 60f)
        assertEquals(150f, tiny.width, 0.5f)
    }

    @Test
    fun `largest frame of a shape follows quarter turns`() {
        assertEquals(3000f to 3000f, math.largest(1f, sideways = false))
        assertEquals(2400f to 3000f, math.largest(0.8f, sideways = false))
        assertEquals(3000f to 3750f, math.largest(0.8f, sideways = true))
        assertEquals(3000f to 4000f, math.largest(null, sideways = true))
    }

    @Test
    fun `the whole photo is cut whole`() {
        assertEquals(PhotoCut(4000, 3000, 2000f, 1500f, 0f), math.cut(whole))
    }

    @Test
    fun `a quarter turn swaps the sides of the copy`() {
        val turned = math.whole(box, -90f).copy(width = 3000f, height = 4000f)
        assertTrue(math.changes(turned))
        assertEquals(PhotoCut(3000, 4000, 2000f, 1500f, -90f), math.cut(turned))
    }

    @Test
    fun `without a tilt the cut lies on whole pixels of the photo`() {
        for (angle in listOf(0f, -90f, -180f, -270f, 90f)) {
            val cut = math.cut(whole.copy(width = 777.4f, height = 501.6f, x = 33.3f, y = -9.7f, angle = angle))
            val sideways = angle % 180f != 0f
            val left = cut.centerX - (if (sideways) cut.height else cut.width) / 2f
            val top = cut.centerY - (if (sideways) cut.width else cut.height) / 2f
            assertEquals(777, cut.width)
            assertEquals(502, cut.height)
            assertEquals(0f, left % 1f, 0f)
            assertEquals(0f, top % 1f, 0f)
        }
    }

    @Test
    fun `a cut never reaches past the photo`() {
        val odd = CropMath(4001f, 2999f)
        val pose = odd.fit(CropPose(1001f, 501f, x = 9999f, y = 9999f))
        val cut = odd.cut(pose)
        assertTrue(cut.centerX + cut.width / 2f <= 4001f)
        assertTrue(cut.centerY + cut.height / 2f <= 2999f)
    }
}
