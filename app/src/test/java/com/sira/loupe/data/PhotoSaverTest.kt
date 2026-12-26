package com.sira.loupe.data

import com.sira.loupe.data.PhotoSaver.CropArea
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoSaverTest {

    @Test
    fun `file name is the local time to the millisecond`() {
        assertEquals(
            "Loupe_20260304_105107_089.jpg",
            PhotoSaver.fileName(
                Instant.parse("2026-03-04T05:06:07.089Z"),
                ZoneId.of("Asia/Kathmandu"), // UTC+05:45, no DST
            ),
        )
    }

    @Test
    fun `whole frame keeps the whole picture`() {
        assertEquals(
            CropArea(0, 0, 1920, 1080),
            PhotoSaver.cropArea(1920, 1080, FrameRect.Whole),
        )
    }

    @Test
    fun `crop follows the frame`() {
        assertEquals(
            CropArea(250, 150, 500, 300),
            PhotoSaver.cropArea(1000, 600, FrameRect(0.25f, 0.25f, 0.5f, 0.5f)),
        )
    }

    @Test
    fun `crop has even sides and stays in the picture`() {
        for (share in listOf(0.001f, 0.1f, 0.333f, 0.5f, 0.777f)) {
            val corner = FrameRect(1f - share, 1f - share, share, share)
            val area = PhotoSaver.cropArea(101, 57, corner)
            assertEquals("$area", 0, area.width % 2)
            assertEquals("$area", 0, area.height % 2)
            assertTrue("$area", area.width >= 2 && area.height >= 2)
            assertTrue("$area", area.x >= 0 && area.x + area.width <= 101)
            assertTrue("$area", area.y >= 0 && area.y + area.height <= 57)
        }
    }

    @Test
    fun `a single pixel can still be cropped`() {
        assertEquals(CropArea(0, 0, 1, 1), PhotoSaver.cropArea(1, 1, FrameRect.Whole))
    }

    @Test
    fun `small pictures are shown as they are`() {
        assertEquals(emptyList<Pair<Int, Int>>(), PhotoSaver.shrinkSteps(2560, 1920))
    }

    @Test
    fun `large pictures are shown smaller, by half at most each time`() {
        assertEquals(listOf(4080 to 3060, 2560 to 1920), PhotoSaver.shrinkSteps(8160, 6120))
        assertEquals(listOf(1500 to 2560), PhotoSaver.shrinkSteps(3000, 5120))
        assertEquals(1 to 2560, PhotoSaver.shrinkSteps(1, 20_000).last())
    }
}
