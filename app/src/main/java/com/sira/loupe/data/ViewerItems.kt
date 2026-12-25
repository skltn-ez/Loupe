package com.sira.loupe.data

/** Resolves a [ViewerSource] to the same flat newest-first list its grid uses. */
object ViewerItems {

    fun resolve(
        source: ViewerSource,
        allMedia: List<MediaItem>,
        album: Album?,
        opened: MediaItem? = null,
    ): List<MediaItem> = when (source) {
        ViewerSource.All -> allMedia
        ViewerSource.Videos -> TimelineGrouper.videosOnly(allMedia)
        ViewerSource.Opened -> listOfNotNull(opened)
        is ViewerSource.Album -> album?.items ?: emptyList()
    }

    /**
     * Page of the item with [key] ([Favorites.keyFor]), or 0 when it is gone.
     * Looked up by key because the viewer reloads its list, so positions from
     * the grid may have shifted.
     */
    fun startPage(items: List<MediaItem>, key: Long): Int =
        items.indexOfFirst { Favorites.keyFor(it) == key }.coerceAtLeast(0)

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
