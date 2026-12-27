package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CleanUpTest {

    private fun item(id: Long, isVideo: Boolean = false, size: Long? = 100L) = MediaItem(
        id = id,
        contentUri = "content://media/$id",
        isVideo = isVideo,
        dateTaken = null,
        dateAdded = 0L,
        durationMs = 0L,
        width = 0,
        height = 0,
        bucketId = null,
        bucketName = null,
        file = size?.let { FileDetails("IMG_$id.jpg", it, modifiedAt = 7L, folder = 1L) },
    )

    private fun decided(vararg choices: Pair<MediaItem, Boolean>) =
        choices.associate { (item, keep) -> Favorites.keyFor(item) to CleanUp.decision(item, keep) }

    @Test
    fun `items are split by what was chosen, in their own order`() {
        val items = (1L..5L).map { item(it) }
        val piles = CleanUp.split(items, decided(items[3] to false, items[0] to false, items[1] to true))
        assertEquals(listOf(items[2], items[4]), piles.waiting)
        assertEquals(listOf(items[0], items[3]), piles.toTrash)
        assertEquals(listOf(items[1]), piles.kept)
    }

    @Test
    fun `a photo and a video with the same id are apart`() {
        val photo = item(1)
        val video = item(1, isVideo = true)
        val piles = CleanUp.split(listOf(photo, video), decided(photo to false))
        assertEquals(listOf(video), piles.waiting)
        assertEquals(listOf(photo), piles.toTrash)
    }

    @Test
    fun `another file under the same id is asked about again`() {
        val piles = CleanUp.split(listOf(item(1, size = 200L)), decided(item(1, size = 100L) to false))
        assertEquals(1, piles.waiting.size)
        assertEquals(emptyList<MediaItem>(), piles.toTrash)
    }

    @Test
    fun `decisions survive being stored`() {
        for (made in listOf(Decision(true, 5L, 6L), Decision(false, 5L, 6L), Decision(true, null, null))) {
            assertEquals(made, CleanUp.decode(CleanUp.encode(made)))
        }
    }

    @Test
    fun `anything else stored is no decision`() {
        for (text in listOf("", "keep", "maybe,1,2", "keep,1,2,3")) assertEquals(null, CleanUp.decode(text))
    }
}
