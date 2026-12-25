package com.sira.loupe.ui.player

import com.sira.loupe.data.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoQueueTest {
    private fun item(id: Long, isVideo: Boolean) = MediaItem(
        id = id, contentUri = "uri$id", isVideo = isVideo, dateTaken = null, dateAdded = 0,
        durationMs = 0, width = 0, height = 0, bucketId = null, bucketName = null,
    )

    private val queue = VideoQueue.of(
        listOf(item(1, true), item(2, false), item(3, true), item(4, false), item(5, true)),
    )

    @Test
    fun `next and previous skip photos`() {
        assertEquals(3L, queue.neighbour("uri1", 1)?.id)
        assertEquals(1L, queue.neighbour("uri3", -1)?.id)
    }

    @Test
    fun `nothing past the ends or for a video that isn't listed`() {
        assertNull(queue.neighbour("uri5", 1))
        assertNull(queue.neighbour("uri1", -1))
        assertNull(queue.neighbour("uri9", 1))
        assertNull(queue.neighbour(null, 1))
    }

    @Test
    fun `the floating window shows what it has room for`() {
        assertEquals(
            listOf(FloatingAction.Back, FloatingAction.Pause, FloatingAction.Forward),
            FloatingAction.shown(3, isPlaying = true, hasNext = true),
        )
        assertEquals(
            listOf(FloatingAction.Back, FloatingAction.Play, FloatingAction.Forward, FloatingAction.Next),
            FloatingAction.shown(5, isPlaying = false, hasNext = true),
        )
        assertEquals(3, FloatingAction.shown(5, isPlaying = false, hasNext = false).size)
    }
}
