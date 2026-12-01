package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerItemsTest {

    private fun item(id: Long, isVideo: Boolean = false, bucketId: Long? = null) =
        MediaItem(
            id = id,
            contentUri = "content://media/$id",
            isVideo = isVideo,
            dateTaken = 1000L * id,
            dateAdded = 1000L * id,
            durationMs = if (isVideo) 1000L else 0L,
            width = 100,
            height = 100,
            bucketId = bucketId,
            bucketName = "b$id",
        )

    @Test
    fun `All resolves the full list unchanged`() {
        val items = listOf(item(3), item(2), item(1))
        val resolved = ViewerItems.resolve(ViewerSource.All, items, null)
        assertEquals(listOf(3L, 2L, 1L), resolved.map { it.id })
    }

    @Test
    fun `Videos resolves only videos in order`() {
        val items = listOf(item(4, isVideo = true), item(3), item(2, isVideo = true), item(1))
        val resolved = ViewerItems.resolve(ViewerSource.Videos, items, null)
        assertEquals(listOf(4L, 2L), resolved.map { it.id })
    }

    @Test
    fun `Album resolves album items regardless of all list`() {
        val album = Album(id = 7L, name = "Cam", items = listOf(item(9), item(8)))
        val all = listOf(item(1), item(2))
        val resolved = ViewerItems.resolve(ViewerSource.Album(7L), all, album)
        assertEquals(listOf(9L, 8L), resolved.map { it.id })
    }

    @Test
    fun `Album with missing album resolves empty`() {
        val resolved = ViewerItems.resolve(ViewerSource.Album(7L), listOf(item(1)), null)
        assertTrue(resolved.isEmpty())
    }

    @Test
    fun `clampIndex handles negative, past end and empty`() {
        assertEquals(0, ViewerItems.clampIndex(-5, 10))
        assertEquals(9, ViewerItems.clampIndex(99, 10))
        assertEquals(4, ViewerItems.clampIndex(4, 10))
        assertEquals(0, ViewerItems.clampIndex(3, 0))
        assertEquals(0, ViewerItems.clampIndex(-1, 0))
    }

    @Test
    fun `indexAfterRemoval shows next item for middle removal`() {
        // removed index 1 of 5 -> new size 4, next item slides into index 1
        assertEquals(1, ViewerItems.indexAfterRemoval(removedIndex = 1, newSize = 4))
        assertEquals(0, ViewerItems.indexAfterRemoval(removedIndex = 0, newSize = 4))
    }

    @Test
    fun `indexAfterRemoval shows previous item when last removed`() {
        // removed last index 4 of 5 -> new size 4, show new last index 3
        assertEquals(3, ViewerItems.indexAfterRemoval(removedIndex = 4, newSize = 4))
    }

    @Test
    fun `indexAfterRemoval returns null when list becomes empty`() {
        assertEquals(null, ViewerItems.indexAfterRemoval(removedIndex = 0, newSize = 0))
    }
}
