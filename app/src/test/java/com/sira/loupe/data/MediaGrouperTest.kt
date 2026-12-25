package com.sira.loupe.data

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaGrouperTest {

    private fun item(
        id: Long,
        isVideo: Boolean = false,
        dateTaken: Long? = null,
        dateAdded: Long = 0L,
        durationMs: Long = 0L,
        bucketId: Long? = null,
        bucketName: String? = null,
    ) = MediaItem(
        id = id,
        contentUri = "content://media/$id",
        isVideo = isVideo,
        dateTaken = dateTaken,
        dateAdded = dateAdded,
        durationMs = durationMs,
        width = 100,
        height = 100,
        bucketId = bucketId,
        bucketName = bucketName,
    )

    @Test
    fun `favorites album is always first`() {
        val albums = MediaGrouper.groupIntoAlbums(
            listOf(item(1, bucketId = 10, bucketName = "Camera")),
        )
        assertTrue(albums.first().isFavorites)
        assertEquals("Favorites", albums.first().name)
    }

    @Test
    fun `items are grouped by bucket`() {
        val albums = MediaGrouper.groupIntoAlbums(
            listOf(
                item(1, bucketId = 10, bucketName = "Camera"),
                item(2, bucketId = 10, bucketName = "Camera"),
                item(3, bucketId = 20, bucketName = "Screenshots"),
                item(4, isVideo = true, bucketId = 10, bucketName = "Camera"),
            ),
        )
        val camera = albums.first { it.id == 10L }
        val screenshots = albums.first { it.id == 20L }
        assertEquals(3, camera.count)
        assertEquals(1, screenshots.count)
    }

    @Test
    fun `null bucket name falls back to Unknown`() {
        val albums = MediaGrouper.groupIntoAlbums(
            listOf(item(1, bucketId = 10, bucketName = null)),
        )
        assertEquals("Unknown", albums.first { it.id == 10L }.name)
    }

    @Test
    fun `items are sorted newest first`() {
        val albums = MediaGrouper.groupIntoAlbums(
            listOf(
                item(1, dateTaken = 1000L, bucketId = 10),
                item(2, dateTaken = 3000L, bucketId = 10),
                item(3, dateTaken = 2000L, bucketId = 10),
            ),
        )
        assertEquals(listOf(2L, 3L, 1L), albums.first { it.id == 10L }.items.map { it.id })
    }

    @Test
    fun `missing dateTaken falls back to dateAdded`() {
        val albums = MediaGrouper.groupIntoAlbums(
            listOf(
                item(1, dateTaken = null, dateAdded = 10L),    // 10_000 ms
                item(2, dateTaken = null, dateAdded = 20L),    // 20_000 ms
                item(3, dateTaken = 25_000L, dateAdded = 1L),  // explicit wins
            ),
        )
        assertEquals(listOf(3L, 2L, 1L), albums.first { it.id != Album.FAVORITES_ID }.items.map { it.id })
    }

    @Test
    fun `album counts match item totals`() {
        val items = (1L..7L).map { item(it, bucketId = if (it % 2 == 0L) 10L else 20L, bucketName = "B") }
        val albums = MediaGrouper.groupIntoAlbums(items)
        val nonFavorites = albums.filter { !it.isFavorites }
        assertEquals(7, nonFavorites.sumOf { it.count })
        assertEquals(4, nonFavorites.first { it.id == 20L }.count)
        assertEquals(3, nonFavorites.first { it.id == 10L }.count)
    }

    @Test
    fun `formatDuration handles zero`() {
        assertEquals("0:00", MediaGrouper.formatDuration(0L))
        assertEquals("0:00", MediaGrouper.formatDuration(-5000L))
    }

    @Test
    fun `formatDuration formats seconds`() {
        assertEquals("0:09", MediaGrouper.formatDuration(9_000L))
        assertEquals("1:24", MediaGrouper.formatDuration(84_000L))
    }

    @Test
    fun `formatDuration formats hours`() {
        assertEquals("1:02:03", MediaGrouper.formatDuration(3_723_000L))
    }

    @Test
    fun `sideways videos swap width and height`() {
        assertEquals(1920 to 1080, MediaGrouper.shownSize(1920, 1080, 0))
        assertEquals(1080 to 1920, MediaGrouper.shownSize(1920, 1080, 90))
        assertEquals(1920 to 1080, MediaGrouper.shownSize(1920, 1080, 180))
        assertEquals(1080 to 1920, MediaGrouper.shownSize(1920, 1080, 270))
    }

    @Test
    fun `recent holds today and the six days before in local time`() {
        fun taken(id: Long, at: String) = item(id, dateTaken = Instant.parse(at).toEpochMilli())
        val album = MediaGrouper.recentAlbum(
            items = listOf(
                taken(1, "2026-12-03T18:14:59.999Z"), // still 3 Dec in Kathmandu
                taken(2, "2026-12-03T18:15:00Z"), // 4 Dec 00:00
                taken(3, "2026-12-10T11:00:00Z"),
                taken(4, "2026-12-08T11:00:00Z"),
            ),
            now = Instant.parse("2026-12-10T12:00:00Z"),
            zone = ZoneId.of("Asia/Kathmandu"), // UTC+05:45, no DST
        )
        assertEquals(listOf(3L, 4L, 2L), album.items.map { it.id })
        assertTrue(album.isRecent)
        assertEquals("Recent", album.name)
    }

    @Test
    fun `recent goes by dateAdded without a dateTaken`() {
        val now = Instant.parse("2026-12-10T12:00:00Z")
        val items = listOf(
            item(1, dateAdded = now.epochSecond),
            item(2, dateAdded = now.epochSecond - 30 * 86_400L),
        )
        val album = MediaGrouper.recentAlbum(items, now, ZoneId.of("UTC"))
        assertEquals(listOf(1L), album.items.map { it.id })
    }
}
