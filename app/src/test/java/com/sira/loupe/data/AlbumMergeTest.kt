package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumMergeTest {

    private val camera = FolderPlace("external_primary", "DCIM/Camera/")
    private val pictures = FolderPlace("external_primary", "Pictures/")
    private val movies = FolderPlace("external_primary", "Movies/")
    private val download = FolderPlace("external_primary", "Download/")
    private val sdCard = FolderPlace("1234-5678", "DCIM/Camera/")

    private var nextId = 1L

    private fun photo(place: FolderPlace?) = item(isVideo = false, place = place)

    private fun video(place: FolderPlace?) = item(isVideo = true, place = place)

    private fun item(isVideo: Boolean, place: FolderPlace?) = MediaItem(
        id = nextId++,
        contentUri = "content://media/${nextId}",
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

    private fun album(id: Long, name: String, vararg items: MediaItem) =
        Album(id = id, name = name, items = items.toList())

    @Test
    fun `normal albums can be picked, Recent, Favorites and albums without a place cannot`() {
        assertTrue(AlbumMerge.canPick(album(10L, "Camera", photo(camera))))
        assertFalse(AlbumMerge.canPick(album(Album.RECENT_ID, "Recent", photo(camera))))
        assertFalse(AlbumMerge.canPick(album(Album.FAVORITES_ID, "Favorites", photo(camera))))
        assertFalse(AlbumMerge.canPick(album(11L, "Loose", photo(null))))
    }

    @Test
    fun `moved items are the ones of the other albums not already in the target`() {
        val cam = album(1L, "Camera", photo(camera), photo(camera))
        val pics = album(2L, "Pictures", photo(pictures), photo(pictures))
        val moved = AlbumMerge.movedItems(listOf(cam, pics), cam)
        assertEquals(pics.items.map { it.id }, moved.map { it.id })
    }

    @Test
    fun `two albums on one volume can be kept`() {
        val cam = album(1L, "Camera", photo(camera))
        val pics = album(2L, "Pictures", photo(pictures))
        assertTrue(AlbumMerge.canKeep(listOf(cam, pics), cam))
        assertTrue(AlbumMerge.canKeep(listOf(cam, pics), pics))
        assertNull(AlbumMerge.reasonNotKept(listOf(cam, pics), cam))
    }

    @Test
    fun `three albums move every other album into the target`() {
        val cam = album(1L, "Camera", photo(camera))
        val pics = album(2L, "Pictures", photo(pictures), photo(pictures))
        val shots = album(3L, "Screenshots", photo(FolderPlace("external_primary", "DCIM/Screenshots/")))
        val picked = listOf(cam, pics, shots)
        assertEquals(3, AlbumMerge.movedItems(picked, cam).size)
        assertTrue(AlbumMerge.canKeep(picked, cam))
    }

    @Test
    fun `a target on another volume cannot be kept`() {
        val cam = album(1L, "Camera", photo(camera))
        val card = album(2L, "Card", photo(sdCard))
        val picked = listOf(cam, card)
        assertFalse(AlbumMerge.canKeep(picked, cam))
        assertFalse(AlbumMerge.canKeep(picked, card))
        assertEquals("Can't be kept: other storage", AlbumMerge.reasonNotKept(picked, cam))
    }

    @Test
    fun `a photo cannot be kept in Movies`() {
        val movieFolder = album(1L, "Movies", photo(movies))
        val cam = album(2L, "Camera", photo(camera))
        val picked = listOf(movieFolder, cam)
        assertFalse(AlbumMerge.canKeep(picked, movieFolder))
        assertEquals(
            "Can't be kept: Android doesn't allow it",
            AlbumMerge.reasonNotKept(picked, movieFolder),
        )
        assertTrue(AlbumMerge.canKeep(picked, cam))
    }

    @Test
    fun `videos only can be kept in Movies`() {
        val movieFolder = album(1L, "Movies", video(movies))
        val clips = album(2L, "Clips", video(camera), video(camera))
        val picked = listOf(movieFolder, clips)
        assertTrue(AlbumMerge.canKeep(picked, movieFolder))
        assertNull(AlbumMerge.reasonNotKept(picked, movieFolder))
    }

    @Test
    fun `a photo in Download and a photo in Movies leave no possible target`() {
        val movieFolder = album(1L, "Movies", photo(movies))
        val downloads = album(2L, "Download", photo(download))
        val picked = listOf(movieFolder, downloads)
        assertFalse(AlbumMerge.canKeep(picked, movieFolder))
        assertFalse(AlbumMerge.canKeep(picked, downloads))
        assertNull(AlbumMerge.firstChoice(picked))
    }

    @Test
    fun `first choice is the possible target with the most items`() {
        val cam = album(1L, "Camera", photo(camera))
        val pics = album(2L, "Pictures", photo(pictures), photo(pictures), photo(pictures))
        assertSame(pics, AlbumMerge.firstChoice(listOf(cam, pics)))
    }

    @Test
    fun `first choice takes the first of equal albums`() {
        val cam = album(1L, "Camera", photo(camera), photo(camera))
        val pics = album(2L, "Pictures", photo(pictures), photo(pictures))
        assertSame(cam, AlbumMerge.firstChoice(listOf(cam, pics)))
        assertSame(pics, AlbumMerge.firstChoice(listOf(pics, cam)))
    }

    @Test
    fun `first choice skips a target that cannot be kept`() {
        val movieFolder = album(1L, "Movies", photo(movies), photo(movies), photo(movies))
        val cam = album(2L, "Camera", photo(camera))
        assertSame(cam, AlbumMerge.firstChoice(listOf(movieFolder, cam)))
    }

    @Test
    fun `movedItems is empty for a target without a place`() {
        val loose = album(1L, "Loose", photo(null))
        val cam = album(2L, "Camera", photo(camera))
        assertTrue(AlbumMerge.movedItems(listOf(loose, cam), loose).isEmpty())
        assertFalse(AlbumMerge.canKeep(listOf(loose, cam), loose))
    }
}
