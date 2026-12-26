package com.sira.loupe.data

import com.sira.loupe.data.favorites.FavoriteEntity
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

    private fun file(name: String, size: Long = name.hashCode().toLong(), modifiedAt: Long = 50, folder: Long = 7) =
        FileDetails(name, size, modifiedAt, folder)

    private fun photo(id: Long, file: FileDetails?) = item(id).copy(file = file)

    private fun heart(id: Long, file: FileDetails?, isVideo: Boolean = false) =
        FavoriteEntity(Favorites.keyFor(item(id, isVideo)), addedAt = 5, file)

    /** The hearts after following [items], as the database would hold them. */
    private fun followed(hearts: List<FavoriteEntity>, items: List<MediaItem>): Set<FavoriteEntity> {
        val changes = Favorites.follow(hearts, items)
        val after = hearts.associateBy { it.mediaId }.toMutableMap()
        changes.forEach { after.remove(it.from.mediaId) }
        changes.forEach { change -> change.to?.let { after[it.mediaId] = it } }
        return after.values.toSet()
    }

    @Test
    fun `album keeps only favorited items, newest first, cover is newest`() {
        // items arrive newest-first
        val items = listOf(item(3, added = 300), item(2, added = 200), item(1, added = 100))
        val album = Favorites.album(setOf(Favorites.keyFor(items[0]), Favorites.keyFor(items[2])), items)
        assertEquals(3L, album.cover?.id)
        assertEquals(listOf(3L, 1L), album.items.map { it.id })
    }

    @Test
    fun `album is empty when no favorites or nothing matches`() {
        val empty = Favorites.album(emptySet(), listOf(item(1)))
        assertEquals(0, empty.count)
        assertTrue(empty.isFavorites)
        assertEquals(0, Favorites.album(setOf(123456L), listOf(item(1))).count)
    }

    @Test
    fun `hearts of missing files stay`() {
        val hearts = listOf(heart(1, file("a")), heart(2, file("b")), heart(3, null))
        assertEquals(hearts.toSet(), followed(hearts, listOf(photo(1, file("a")))))
        assertEquals(hearts.toSet(), followed(hearts, emptyList()))
    }

    @Test
    fun `nothing to change when all is up to date`() {
        assertTrue(Favorites.follow(listOf(heart(1, file("a"))), listOf(photo(1, file("a")))).isEmpty())
    }

    @Test
    fun `hearts without details get them`() {
        assertEquals(
            setOf(heart(1, file("a"))),
            followed(listOf(heart(1, null)), listOf(photo(1, file("a")))),
        )
    }

    @Test
    fun `an edited, renamed or moved file keeps its heart and gets new details`() {
        val old = listOf(heart(1, file("a")))
        val edited = file("a", size = 9, modifiedAt = 99)
        val renamed = file("a").copy(name = "z")
        val moved = file("a", folder = 8)
        for (now in listOf(edited, renamed, moved)) {
            assertEquals(setOf(heart(1, now)), followed(old, listOf(photo(1, now))))
        }
    }

    @Test
    fun `hearts follow their files to new ids`() {
        val hearts = listOf(heart(1, file("a")), heart(2, file("b")))
        val items = listOf(photo(101, file("a")), photo(102, file("b")), photo(103, file("c")))
        assertEquals(setOf(heart(101, file("a")), heart(102, file("b"))), followed(hearts, items))
    }

    @Test
    fun `hearts follow their files when ids trade places`() {
        val hearts = listOf(heart(1, file("a")), heart(2, file("b")))
        val items = listOf(photo(2, file("a")), photo(1, file("b")))
        assertEquals(setOf(heart(2, file("a")), heart(1, file("b"))), followed(hearts, items))
    }

    @Test
    fun `a heart does not take the place of a missing one`() {
        // b is on a card that is out, and a now has b's old id.
        val hearts = listOf(heart(1, file("a")), heart(2, file("b")))
        assertEquals(hearts.toSet(), followed(hearts, listOf(photo(2, file("a")))))
        val back = listOf(photo(2, file("a")), photo(9, file("b")))
        assertEquals(setOf(heart(2, file("a")), heart(9, file("b"))), followed(hearts, back))
    }

    @Test
    fun `a heart does not move to a copy in another folder or to a video`() {
        val hearts = listOf(heart(1, file("a")))
        val copy = photo(2, file("a", folder = 8))
        val video = item(3, isVideo = true).copy(file = file("a"))
        assertEquals(hearts.toSet(), followed(hearts, listOf(copy, video)))
    }

    @Test
    fun `an old heart goes when its file has a new one`() {
        val hearts = listOf(heart(1, file("a")), heart(2, file("a")))
        assertEquals(setOf(heart(2, file("a"))), followed(hearts, listOf(photo(2, file("a")))))
    }
}
