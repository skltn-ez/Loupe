package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Test

class EssentialAlbumsTest {

    private fun item(id: Long, bucket: Long?) = MediaItem(
        id = id,
        contentUri = "content://media/$id",
        isVideo = false,
        dateTaken = id,
        dateAdded = 0L,
        durationMs = 0L,
        width = 1,
        height = 1,
        bucketId = bucket,
        bucketName = bucket?.toString(),
    )

    private val items = listOf(item(5, 10), item(4, 20), item(3, null), item(2, 10), item(1, 30))

    @Test
    fun `everything shows while nothing is switched off`() {
        assertEquals(items, EssentialAlbums.shown(items, emptySet()))
    }

    @Test
    fun `items of switched off albums are left out, in the same order`() {
        assertEquals(listOf(4L, 3L), EssentialAlbums.shown(items, setOf(10L, 30L)).map { it.id })
    }

    @Test
    fun `the album of items without a folder can be switched off too`() {
        val unknown = MediaGrouper.groupIntoAlbums(items).first { it.name == "Unknown" }
        assertEquals(listOf(5L, 4L, 2L, 1L), EssentialAlbums.shown(items, setOf(unknown.id)).map { it.id })
    }

    @Test
    fun `recent and favorites are not offered`() {
        val albums = listOf(MediaGrouper.recentAlbum(items)) + MediaGrouper.groupIntoAlbums(items)
        assertEquals(4, EssentialAlbums.choices(albums).size)
    }

    @Test
    fun `switching one album leaves the others alone`() {
        assertEquals(setOf(10L, 20L), EssentialAlbums.set(setOf(10L), 20L, essential = false))
        assertEquals(setOf(10L), EssentialAlbums.set(setOf(10L, 20L), 20L, essential = true))
    }

    @Test
    fun `switching all keeps what was chosen for albums that are away`() {
        val albums = listOf(Album(10, "A", emptyList()), Album(20, "B", emptyList()))
        assertEquals(setOf(99L, 10L, 20L), EssentialAlbums.setAll(setOf(99L), albums, essential = false))
        assertEquals(setOf(99L), EssentialAlbums.setAll(setOf(99L, 10L), albums, essential = true))
    }
}
