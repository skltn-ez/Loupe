package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerActionsTest {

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

    @Test
    fun `share mime fits one kind of item`() {
        assertEquals("video/*", ViewerActions.shareMime(listOf(item(true), item(true))))
        assertEquals("image/*", ViewerActions.shareMime(listOf(item(false))))
    }

    @Test
    fun `share mime is open for photos and videos together`() {
        assertEquals("*/*", ViewerActions.shareMime(listOf(item(true), item(false))))
    }
}
