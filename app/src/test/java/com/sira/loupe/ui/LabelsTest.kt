package com.sira.loupe.ui

import com.sira.loupe.data.MediaItem
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelsTest {

    @Test
    fun `hidden albums say where they are missing`() {
        assertEquals("All show in Pictures and Videos", Labels.hiddenAlbums(0, us))
        assertEquals("2 hidden from Pictures and Videos", Labels.hiddenAlbums(2, us))
    }

    @Test
    fun `count groups thousands without a unit`() {
        assertEquals("0", Labels.count(0, Locale.US))
        assertEquals("2,341", Labels.count(2341, Locale.US))
    }

    private val us = Locale.US

    @Test
    fun `singular for one`() {
        assertEquals("1 item", Labels.items(1, us))
        assertEquals("1 video", Labels.videos(1, us))
        assertEquals("1 album", Labels.albums(1, us))
    }

    @Test
    fun `plural for zero and many`() {
        assertEquals("0 items", Labels.items(0, us))
        assertEquals("0 videos", Labels.videos(0, us))
        assertEquals("96 videos", Labels.videos(96, us))
        assertEquals("6 albums", Labels.albums(6, us))
    }

    @Test
    fun `large counts use locale grouping`() {
        assertEquals("2,341 items", Labels.items(2341, us))
    }

    @Test
    fun `counter formats position and total`() {
        assertEquals("1 / 1", Labels.counter(1, 1, us))
        assertEquals("3 / 2,341", Labels.counter(3, 2341, us))
    }

    @Test
    fun `zoom badge shows factor above 1x`() {
        assertEquals("2.5×", Labels.zoomBadge(2.5f))
        assertEquals("6×", Labels.zoomBadge(6f))
        assertEquals("3.7×", Labels.zoomBadge(3.74f))
    }

    @Test
    fun `zoom badge hidden at 1x`() {
        assertEquals(null, Labels.zoomBadge(1f))
        assertEquals(null, Labels.zoomBadge(1.005f))
    }

    private fun item(isVideo: Boolean) = MediaItem(
        id = 1L,
        contentUri = "content://media/1",
        isVideo = isVideo,
        dateTaken = null,
        dateAdded = 0L,
        durationMs = 0L,
        width = 0,
        height = 0,
        bucketId = null,
        bucketName = null,
    )

    private fun summary(photos: Int, videos: Int) =
        Labels.summary(List(photos) { item(false) } + List(videos) { item(true) }, us)

    @Test
    fun `summary names only what is there`() {
        assertEquals("12 photos, 1 video", summary(photos = 12, videos = 1))
        assertEquals("1 photo", summary(photos = 1, videos = 0))
        assertEquals("2 videos", summary(photos = 0, videos = 2))
        assertEquals("0 photos", summary(photos = 0, videos = 0))
    }

    @Test
    fun `pixels shows width and height`() {
        assertEquals("4032 × 3024", Labels.pixels(4032, 3024))
    }

    @Test
    fun `file size picks a readable unit`() {
        assertEquals("0 B", Labels.fileSize(0, us))
        assertEquals("999 B", Labels.fileSize(999, us))
        assertEquals("840 KB", Labels.fileSize(840_000, us))
        assertEquals("3.1 MB", Labels.fileSize(3_100_000, us))
        assertEquals("123 MB", Labels.fileSize(123_400_000, us))
        assertEquals("2.5 GB", Labels.fileSize(2_500_000_000, us))
    }

    @Test
    fun `file size never rounds up to 1000 of a unit`() {
        assertEquals("999 KB", Labels.fileSize(999_499, us))
        assertEquals("1.0 MB", Labels.fileSize(999_500, us))
        assertEquals("100 MB", Labels.fileSize(99_960_000, us))
    }

    @Test
    fun `moved says how many went and how many did not`() {
        assertEquals("120 items moved to Camera", Labels.moved(120, 0, "Camera", us))
        assertEquals("1 item moved to Camera", Labels.moved(1, 0, "Camera", us))
        assertEquals("118 items moved to Camera, 2 couldn't be moved", Labels.moved(118, 2, "Camera", us))
        assertEquals("1 item moved to Camera, 1 couldn't be moved", Labels.moved(1, 1, "Camera", us))
    }

    @Test
    fun `moved says so when nothing moved`() {
        assertEquals("Couldn't move anything", Labels.moved(0, 2, "Camera", us))
        assertEquals("Couldn't move anything", Labels.moved(0, 0, "Camera", us))
    }

    @Test
    fun `merge note reads singular for one item and for two albums`() {
        assertEquals(
            "1 item moves into Camera. The other album disappears. This can't be undone.",
            Labels.mergeNote(1, "Camera", 2, us),
        )
    }

    @Test
    fun `merge note reads plural for many items and albums`() {
        assertEquals(
            "120 items move into Camera. The other albums disappear. This can't be undone.",
            Labels.mergeNote(120, "Camera", 3, us),
        )
        assertEquals(
            "2 items move into Camera. The other album disappears. This can't be undone.",
            Labels.mergeNote(2, "Camera", 2, us),
        )
    }
}
