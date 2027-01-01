package com.sira.loupe.data

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Which folders a file may be moved into, and which files still need to move there. */
object AlbumMove {
    /** Most files moved in one go. */
    const val MAX_MOVED = 2000

    private val photoFolders = setOf("DCIM", "PICTURES")
    private val videoFolders = setOf("DCIM", "PICTURES", "MOVIES")

    /**
     * True if [item] is on the same volume as [to], and [to] is in a top folder where Android
     * lets Loupe put this kind of file.
     */
    fun canMove(item: MediaItem, to: FolderPlace): Boolean {
        val from = item.place ?: return false
        if (from.volume != to.volume) return false
        val allowed = if (item.isVideo) videoFolders else photoFolders
        return to.path.substringBefore('/').uppercase() in allowed
    }

    /**
     * Calls [update] for each of [items] that can go to [to], and returns the ones it moved. It gives
     * how many files it changed. Whatever it throws for one file goes to [onError]; the others still move.
     */
    suspend fun moveEach(
        items: List<MediaItem>,
        to: FolderPlace,
        onError: (RuntimeException) -> Unit,
        update: (MediaItem) -> Int,
    ): List<MediaItem> {
        val moved = mutableListOf<MediaItem>()
        for (item in items) {
            currentCoroutineContext().ensureActive()
            if (!canMove(item, to)) continue
            try {
                if (update(item) >= 1) moved += item
            } catch (e: RuntimeException) {
                onError(e)
            }
        }
        return moved
    }

    /** The items that are not already in [to], in their order. Those with no place count as elsewhere. */
    fun toMove(items: List<MediaItem>, to: FolderPlace): List<MediaItem> = items.filter { item ->
        val place = item.place
        place == null || place.volume != to.volume || !place.path.equals(to.path, ignoreCase = true)
    }
}
