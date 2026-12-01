package com.sira.loupe.data

/** Resolves a [ViewerSource] to the same flat newest-first list its grid uses. */
object ViewerItems {

    fun resolve(
        source: ViewerSource,
        allMedia: List<MediaItem>,
        album: Album?,
    ): List<MediaItem> = when (source) {
        ViewerSource.All -> allMedia
        ViewerSource.Videos -> TimelineGrouper.videosOnly(allMedia)
        is ViewerSource.Album -> album?.items ?: emptyList()
    }

    /** Clamps [index] into `[0, size)`; returns 0 for an empty list. */
    fun clampIndex(index: Int, size: Int): Int =
        if (size <= 0) 0 else index.coerceIn(0, size - 1)

    /**
     * Pager page to show after removing the item at [removedIndex]: the next
     * item slides into the same index, the previous item when the last one was
     * removed, or null when the list became empty (caller goes back).
     */
    fun indexAfterRemoval(removedIndex: Int, newSize: Int): Int? =
        if (newSize <= 0) {
            null
        } else {
            removedIndex.coerceIn(0, newSize - 1)
        }
}
