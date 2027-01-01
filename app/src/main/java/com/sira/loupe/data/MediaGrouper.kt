package com.sira.loupe.data

import java.time.Instant
import java.time.ZoneId

object MediaGrouper {

    /** Size as shown: MediaStore keeps the width and height of rotated items unrotated. */
    fun shownSize(width: Int, height: Int, orientation: Int): Pair<Int, Int> =
        if (orientation % 180 == 0) width to height else height to width

    private const val NO_BUCKET_ID = Long.MIN_VALUE + 1
    private const val UNKNOWN_ALBUM_NAME = "Unknown"
    private const val FAVORITES_NAME = "Favorites"

    /** The [Album.id] of the album that holds [item]. */
    fun albumId(item: MediaItem): Long = item.bucketId ?: NO_BUCKET_ID

    fun effectiveTimestamp(item: MediaItem): Long =
        item.dateTaken ?: item.dateAdded * 1000L

    fun sortByNewest(items: List<MediaItem>): List<MediaItem> =
        items.sortedWith(
            compareByDescending<MediaItem> { effectiveTimestamp(it) }
                .thenByDescending { it.id }
        )

    fun groupIntoAlbums(
        items: List<MediaItem>,
        favorites: Album = favoritesAlbum(),
    ): List<Album> {
        val sorted = sortByNewest(items)
        val albums = sorted
            .groupBy(::albumId)
            .map { (bucketId, bucketItems) ->
                Album(
                    id = bucketId,
                    name = bucketItems.firstNotNullOfOrNull { it.bucketName }
                        ?: UNKNOWN_ALBUM_NAME,
                    items = bucketItems,
                )
            }
            .sortedWith(
                compareByDescending<Album> { effectiveTimestamp(it.items.first()) }
                    .thenBy { it.name.lowercase() }
            )
        return listOf(favorites) + albums
    }

    const val RECENT_DAYS = 7
    private const val RECENT_NAME = "Recent"

    /** What was taken today or in the [RECENT_DAYS] - 1 days before, newest first. */
    fun recentAlbum(
        items: List<MediaItem>,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Album {
        val start = now.atZone(zone).toLocalDate()
            .minusDays(RECENT_DAYS - 1L)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        return Album(
            id = Album.RECENT_ID,
            name = RECENT_NAME,
            items = sortByNewest(items.filter { effectiveTimestamp(it) >= start }),
        )
    }

    fun favoritesAlbum(): Album = Album(
        id = Album.FAVORITES_ID,
        name = FAVORITES_NAME,
        items = emptyList(),
    )

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }
}
