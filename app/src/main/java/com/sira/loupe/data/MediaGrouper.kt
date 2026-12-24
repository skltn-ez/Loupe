package com.sira.loupe.data

object MediaGrouper {

    /** Size as shown: MediaStore keeps rotated videos' width and height unrotated. */
    fun shownSize(width: Int, height: Int, orientation: Int): Pair<Int, Int> =
        if (orientation % 180 == 0) width to height else height to width

    private const val NO_BUCKET_ID = Long.MIN_VALUE + 1
    private const val UNKNOWN_ALBUM_NAME = "Unknown"
    private const val FAVORITES_NAME = "Favorites"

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
            .groupBy { it.bucketId ?: NO_BUCKET_ID }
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
