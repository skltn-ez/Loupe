package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesTest {

    private fun item(id: Long, isVideo: Boolean = false, added: Long = 0L) = MediaItem(
        id = id,
        contentUri = "content://media/$id",
        isVideo = isVideo,
        dateTaken = null,
        dateAdded = added,
        durationMs = 0L,
        width = 0,
        height = 0,
        bucketId = null,
        bucketName = null,
    )

    @Test
    fun `keyFor distinguishes image and video with same row id`() {
        assertTrue(Favorites.keyFor(item(7, isVideo = false)) != Favorites.keyFor(item(7, isVideo = true)))
        assertEquals(Favorites.keyFor(item(7, false)), Favorites.keyFor(item(7, false)))
    }

    @Test
    fun `buildAlbum keeps only favorited items, newest first, cover is newest`() {
        // items arrive newest-first
        val items = listOf(item(3, added = 300), item(2, added = 200), item(1, added = 100))
        val keys = setOf(
            Favorites.keyFor(items[0]), // newest
            Favorites.keyFor(items[2]), // oldest
        )
        val result = Favorites.buildAlbum(keys, items, libraryComplete = true)
        assertEquals(2, result.album.count)
        assertEquals(3L, result.album.cover?.id)
        assertEquals(listOf(3L, 1L), result.album.items.map { it.id })
        assertTrue(result.staleKeys.isEmpty())
    }

    @Test
    fun `buildAlbum prunes ids missing from MediaStore`() {
        val items = listOf(item(1, added = 100))
        val staleKey = Favorites.keyFor(item(999, added = 999))
        val result = Favorites.buildAlbum(setOf(Favorites.keyFor(items[0]), staleKey), items, libraryComplete = true)
        assertEquals(1, result.album.count)
        assertEquals(setOf(staleKey), result.staleKeys)
    }

    @Test
    fun `buildAlbum keeps hidden favorites when the library is incomplete`() {
        val items = listOf(item(1, added = 100))
        val hiddenKey = Favorites.keyFor(item(999, added = 999))
        val keys = setOf(Favorites.keyFor(items[0]), hiddenKey)
        val result = Favorites.buildAlbum(keys, items, libraryComplete = false)
        assertEquals(listOf(1L), result.album.items.map { it.id })
        assertTrue(result.staleKeys.isEmpty())
    }

    @Test
    fun `buildAlbum empty when no favorites or nothing matches`() {
        val items = listOf(item(1))
        val empty = Favorites.buildAlbum(emptySet(), items, libraryComplete = true)
        assertEquals(0, empty.album.count)
        assertTrue(empty.album.isFavorites)
        assertEquals(Album.FAVORITES_ID, empty.album.id)

        val noMatch = Favorites.buildAlbum(setOf(123456L), items, libraryComplete = true)
        assertEquals(0, noMatch.album.count)
        assertEquals(setOf(123456L), noMatch.staleKeys)
    }
}
