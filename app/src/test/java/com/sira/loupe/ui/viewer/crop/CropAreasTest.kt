package com.sira.loupe.ui.viewer.crop

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CropAreasTest {
    private val math = CropMath(4000f, 3000f)
    private val aspect = 4f / 3f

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
    fun `the pose keeps the area's surface and the aspect`() {
        val area = CropArea(0, 1000f, 500f, 120f, -40f)
        val pose = math.poseOf(area, aspect, 0f)
        assertEquals(500_000f, pose.width * pose.height, 1f)
        assertEquals(aspect, pose.width / pose.height, 0.001f)
        assertEquals(120f, pose.x, 0f)
        assertEquals(-40f, pose.y, 0f)
    }

    @Test
    fun `a quarter turn flips the aspect and swaps the sides`() {
        val area = CropArea(0, 1000f, 500f, 0f, 0f)
        val upright = math.poseOf(area, aspect, 0f)
        val turned = math.poseOf(area, 1f / aspect, -90f)
        assertEquals(upright.width, turned.height, 0.01f)
        assertEquals(upright.height, turned.width, 0.01f)
        assertTrue(upright.width > upright.height)
        assertTrue(turned.height > turned.width)
    }

    @Test
    fun `the pose lies on the photo at any tilt`() {
        val area = CropArea(0, 3000f, 2250f, 700f, -400f)
        for (tilt in -45..45) {
            assertInside(math.poseOf(area, aspect, tilt.toFloat()))
        }
    }

    @Test
    fun `tilting and straightening again returns the area's size`() {
        val area = CropArea(0, 3000f, 2250f, 0f, 0f)
        val tilted = math.poseOf(area, aspect, 30f)
        assertTrue(tilted.width < 3000f)
        val back = math.poseOf(area, aspect, 0f)
        assertEquals(sqrt(3000f * 2250f * aspect), back.width, 0.01f)
        assertEquals(3000f * 2250f, back.width * back.height, 1f)
    }

    @Test
    fun `an area may start only a gap away from other starts and the end`() {
        val starts = listOf(0L, 5_000L)
        assertFalse(CropTimes.canAdd(starts, 0L, 10_000L))
        assertFalse(CropTimes.canAdd(starts, 99L, 10_000L))
        assertTrue(CropTimes.canAdd(starts, 100L, 10_000L))
        assertFalse(CropTimes.canAdd(starts, 4_901L, 10_000L))
        assertTrue(CropTimes.canAdd(starts, 4_900L, 10_000L))
        assertTrue(CropTimes.canAdd(starts, 5_100L, 10_000L))
        assertFalse(CropTimes.canAdd(starts, 9_901L, 10_000L))
        assertTrue(CropTimes.canAdd(starts, 9_900L, 10_000L))
    }

    @Test
    fun `a time snaps to the nearest start only within reach`() {
        val starts = listOf(1_000L, 1_100L)
        assertEquals(1_100L, CropTimes.snap(starts, 1_080L, 200L))
        assertEquals(1_000L, CropTimes.snap(starts, 1_040L, 50L))
        assertEquals(4_950L, CropTimes.snap(listOf(0L, 5_000L), 4_950L, 49L))
        assertEquals(5_000L, CropTimes.snap(listOf(0L, 5_000L), 4_950L, 50L))
        assertEquals(2_000L, CropTimes.snap(emptyList(), 2_000L, 50L))
    }
}
