package com.sira.loupe.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumMoveTest {

    private val main = "external_primary"

    private fun item(id: Long, isVideo: Boolean = false, place: FolderPlace? = null) = MediaItem(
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
        place = place,
    )

    private fun photo(path: String = "Pictures/Holiday/") = item(1, place = FolderPlace(main, path))

    private fun video(path: String = "Movies/Trips/") =
        item(2, isVideo = true, place = FolderPlace(main, path))

    private fun into(path: String, volume: String = main) = FolderPlace(volume, path)

    @Test
    fun `a photo may move into DCIM and Pictures`() {
        assertTrue(AlbumMove.canMove(photo(), into("DCIM/Camera/")))
        assertTrue(AlbumMove.canMove(photo(), into("Pictures/")))
    }

    @Test
    fun `a photo may not move into Movies, Download or Android media`() {
        assertFalse(AlbumMove.canMove(photo(), into("Movies/")))
        assertFalse(AlbumMove.canMove(photo(), into("Download/")))
        assertFalse(AlbumMove.canMove(photo(), into("Android/media/")))
    }

    @Test
    fun `a video may move into DCIM, Pictures and Movies`() {
        assertTrue(AlbumMove.canMove(video(), into("DCIM/Camera/")))
        assertTrue(AlbumMove.canMove(video(), into("Pictures/")))
        assertTrue(AlbumMove.canMove(video(), into("Movies/Trips/")))
    }

    @Test
    fun `a video may not move into Download or Android media`() {
        assertFalse(AlbumMove.canMove(video(), into("Download/")))
        assertFalse(AlbumMove.canMove(video(), into("Android/media/")))
    }

    @Test
    fun `a folder that only starts with an allowed name is not allowed`() {
        assertFalse(AlbumMove.canMove(photo(), into("PicturesOld/")))
        assertFalse(AlbumMove.canMove(video(), into("PicturesOld/")))
    }

    @Test
    fun `the top folder name ignores case`() {
        assertTrue(AlbumMove.canMove(photo(), into("pictures/x/")))
        assertTrue(AlbumMove.canMove(video(), into("dcim/")))
    }

    @Test
    fun `a file on another volume can not move`() {
        assertFalse(AlbumMove.canMove(photo(), into("DCIM/", volume = "1234-ABCD")))
    }

    @Test
    fun `a file with no place can not move`() {
        assertFalse(AlbumMove.canMove(item(3), into("DCIM/")))
    }

    @Test
    fun `toMove drops items already in the folder`() {
        val inside = item(1, place = FolderPlace(main, "DCIM/Camera/"))
        val elsewhere = item(2, place = FolderPlace(main, "Pictures/"))
        val moved = AlbumMove.toMove(listOf(inside, elsewhere), into("DCIM/Camera/"))
        assertEquals(listOf(2L), moved.map { it.id })
    }

    @Test
    fun `toMove ignores case when it compares folders`() {
        val inside = item(1, place = FolderPlace(main, "DCIM/Camera/"))
        assertTrue(AlbumMove.toMove(listOf(inside), into("dcim/camera/")).isEmpty())
    }

    @Test
    fun `toMove keeps an item on another volume with the same path`() {
        val other = item(1, place = FolderPlace("1234-ABCD", "DCIM/Camera/"))
        assertEquals(listOf(1L), AlbumMove.toMove(listOf(other), into("DCIM/Camera/")).map { it.id })
    }

    @Test
    fun `toMove keeps the order and keeps items with no place`() {
        val items = listOf(
            item(5, place = FolderPlace(main, "Pictures/")),
            item(6),
            item(7, place = FolderPlace(main, "DCIM/Camera/")),
            item(8, place = FolderPlace(main, "Download/")),
            item(9),
        )
        val moved = AlbumMove.toMove(items, into("DCIM/Camera/"))
        assertEquals(listOf(5L, 6L, 8L, 9L), moved.map { it.id })
    }

    @Test
    fun `an album takes the place of its first item that has one`() {
        val first = item(1, place = FolderPlace(main, "Pictures/Holiday/"))
        val second = item(2, place = FolderPlace(main, "DCIM/"))
        val album = Album(id = 10L, name = "Holiday", items = listOf(item(0), first, second))
        assertEquals(FolderPlace(main, "Pictures/Holiday/"), album.place)
    }

    @Test
    fun `an album whose first item has no place uses the next one`() {
        val album = Album(
            id = 11L,
            name = "Mixed",
            items = listOf(item(1), item(2, place = FolderPlace(main, "DCIM/Camera/"))),
        )
        assertEquals(FolderPlace(main, "DCIM/Camera/"), album.place)
    }

    @Test
    fun `an album with no place at all has none`() {
        assertNull(Album(id = 12L, name = "Loose", items = listOf(item(1))).place)
    }

    @Test
    fun `Favorites and Recent have no place`() {
        val placed = item(1, place = FolderPlace(main, "DCIM/Camera/"))
        val favorites = Album(Album.FAVORITES_ID, "Favorites", listOf(placed))
        val recent = Album(Album.RECENT_ID, "Recent", listOf(placed))
        assertNull(favorites.place)
        assertNull(recent.place)
    }

    @Test
    fun `moveEach returns every item that was moved`() = runBlocking {
        val items = listOf(photo(), video())
        val moved = AlbumMove.moveEach(items, into("DCIM/Camera/"), onError = { throw it }) { 1 }
        assertEquals(items, moved)
    }

    @Test
    fun `moveEach goes on after a file that fails partway`() = runBlocking {
        val items = (1L..4L).map { item(it, place = FolderPlace(main, "Pictures/")) }
        val errors = mutableListOf<RuntimeException>()
        val moved = AlbumMove.moveEach(items, into("DCIM/Camera/"), onError = { errors += it }) { item ->
            when (item.id) {
                2L -> throw SecurityException("not allowed")
                3L -> 0
                else -> 1
            }
        }
        assertEquals(listOf(1L, 4L), moved.map { it.id })
        assertEquals(1, errors.size)
    }

    @Test
    fun `moveEach never touches an item that can't go there`() = runBlocking {
        val touched = mutableListOf<Long>()
        val moved = AlbumMove.moveEach(listOf(item(5), photo()), into("DCIM/Camera/"), onError = { throw it }) {
            touched += it.id
            1
        }
        assertEquals(listOf(1L), touched)
        assertEquals(listOf(1L), moved.map { it.id })
    }
}
