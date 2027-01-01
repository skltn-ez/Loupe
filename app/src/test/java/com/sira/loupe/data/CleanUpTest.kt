package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CleanUpTest {

    private val trip = FolderPlace("primary", "Pictures/Trip/")
    private val camera = FolderPlace("primary", "DCIM/Camera/")

    private fun item(id: Long, isVideo: Boolean = false, size: Long? = 100L, place: FolderPlace? = null) =
        MediaItem(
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
            place = place,
        )

    private fun decided(vararg choices: Pair<MediaItem, Choice>) =
        choices.associate { (item, choice) -> Favorites.keyFor(item) to CleanUp.decision(item, choice) }

    @Test
    fun `items are split by what was chosen, in their own order`() {
        val items = (1L..5L).map { item(it) }
        val piles = CleanUp.split(
            items,
            decided(items[3] to Choice.Trash, items[0] to Choice.Trash, items[1] to Choice.Keep),
        )
        assertEquals(listOf(items[2], items[4]), piles.waiting)
        assertEquals(listOf(items[0], items[3]), piles.toTrash)
        assertEquals(listOf(items[1]), piles.kept)
        assertEquals(emptyMap<FolderPlace, List<MediaItem>>(), piles.toMove)
    }

    @Test
    fun `moves are split by album, each in order of first appearance`() {
        val items = (1L..5L).map { item(it, place = camera) }
        val piles = CleanUp.split(
            items,
            decided(
                items[1] to Choice.Move(trip),
                items[3] to Choice.Move(FolderPlace("primary", "Pictures/Beach/")),
                items[4] to Choice.Move(trip),
                items[0] to Choice.Trash,
            ),
        )
        assertEquals(listOf(items[2]), piles.waiting)
        assertEquals(listOf(items[0]), piles.toTrash)
        assertEquals(emptyList<MediaItem>(), piles.kept)
        assertEquals(
            mapOf(
                trip to listOf(items[1], items[4]),
                FolderPlace("primary", "Pictures/Beach/") to listOf(items[3]),
            ),
            piles.toMove,
        )
        assertEquals(listOf(trip, FolderPlace("primary", "Pictures/Beach/")), piles.toMove.keys.toList())
    }

    @Test
    fun `a move to the place the item is already in counts as kept`() {
        val inTrip = item(1, place = trip)
        val piles = CleanUp.split(listOf(inTrip), decided(inTrip to Choice.Move(trip)))
        assertEquals(listOf(inTrip), piles.kept)
        assertEquals(emptyMap<FolderPlace, List<MediaItem>>(), piles.toMove)
    }

    @Test
    fun `a photo and a video with the same id are apart`() {
        val photo = item(1)
        val video = item(1, isVideo = true)
        val piles = CleanUp.split(listOf(photo, video), decided(photo to Choice.Trash))
        assertEquals(listOf(video), piles.waiting)
        assertEquals(listOf(photo), piles.toTrash)
    }

    @Test
    fun `another file under the same id is asked about again`() {
        val piles = CleanUp.split(
            listOf(item(1, size = 200L)),
            decided(item(1, size = 100L) to Choice.Trash),
        )
        assertEquals(1, piles.waiting.size)
        assertEquals(emptyList<MediaItem>(), piles.toTrash)
    }

    @Test
    fun `decisions survive being stored`() {
        val made = listOf(
            Decision(Choice.Keep, 5L, 6L),
            Decision(Choice.Trash, 5L, 6L),
            Decision(Choice.Keep, null, null),
            Decision(Choice.Move(trip), 5L, 6L),
            Decision(Choice.Move(FolderPlace("1234-ABCD", "DCIM/My, holiday, 2027/")), null, 6L),
        )
        for (decision in made) {
            assertEquals(decision, CleanUp.decode(CleanUp.encode(decision)))
        }
    }

    @Test
    fun `a move is stored as move, size, modified, volume and path`() {
        val text = CleanUp.encode(Decision(Choice.Move(trip), 5L, 6L))
        assertEquals("move,5,6,primary,Pictures/Trip/", text)
    }

    @Test
    fun `a path with commas is kept whole`() {
        val path = "Pictures/Trip, day 1, 2/"
        assertEquals(
            Decision(Choice.Move(FolderPlace("primary", path)), 5L, 6L),
            CleanUp.decode("move,5,6,primary,$path"),
        )
    }

    @Test
    fun `old stored keep and trash still decode`() {
        assertEquals(Decision(Choice.Keep, 5L, 6L), CleanUp.decode("keep,5,6"))
        assertEquals(Decision(Choice.Trash, 5L, 6L), CleanUp.decode("trash,5,6"))
        assertEquals(Decision(Choice.Keep, null, null), CleanUp.decode("keep,,"))
    }

    @Test
    fun `anything else stored is no decision`() {
        val bad = listOf(
            "",
            "keep",
            "maybe,1,2",
            "keep,1,2,3",
            "trash,1,2,3",
            "move,1,2",
            "move,1,2,primary",
            "move,1,2,,Pictures/Trip/",
            "move,1,2,primary,",
        )
        for (text in bad) assertEquals(text, null, CleanUp.decode(text))
    }
}
