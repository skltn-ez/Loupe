package com.sira.loupe.data

/**
 * Pure favorites logic: stable per-item keys and Favorites-album building
 * with stale-id pruning.
 */
object Favorites {

    /**
     * MediaStore row ids are only unique per table (images vs videos), so the
     * favorites key packs the video flag into the low bit.
     */
    fun keyFor(item: MediaItem): Long =
        item.id * 2L + (if (item.isVideo) 1L else 0L)

    data class AlbumResult(
        val album: Album,
        /** Favorite keys with no matching MediaStore item — safe to delete. */
        val staleKeys: Set<Long>,
    )

    /**
     * Builds the pinned Favorites album from favorite [keys] intersected with
     * [items] (already newest-first). Cover = newest favorite; ids missing
     * from MediaStore are excluded and reported as [AlbumResult.staleKeys],
     * but only when [libraryComplete]: with partial media access a missing
     * item is merely hidden, and its heart must survive.
     */
    fun buildAlbum(
        keys: Set<Long>,
        items: List<MediaItem>,
        libraryComplete: Boolean,
    ): AlbumResult {
        val validKeys = items.mapTo(HashSet()) { keyFor(it) }
        val stale = if (libraryComplete) keys - validKeys else emptySet()
        val favorites = items.filter { keyFor(it) in keys }
        return AlbumResult(
            album = Album(
                id = Album.FAVORITES_ID,
                name = "Favorites",
                items = favorites,
            ),
            staleKeys = stale,
        )
    }
}
