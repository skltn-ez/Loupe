package com.sira.loupe.data

/**
 * What a file looks like from outside. Unlike its id, this stays the same when Android
 * builds its media list anew.
 */
data class FileDetails(
    val name: String,
    val size: Long,
    /** In epoch seconds. */
    val modifiedAt: Long,
    /** [MediaItem.bucketId]: made from the folder's path. */
    val folder: Long,
)

data class MediaItem(
    val id: Long,
    val contentUri: String,
    val isVideo: Boolean,
    val dateTaken: Long?,
    val dateAdded: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bucketId: Long?,
    val bucketName: String?,
    /** When Android deletes it for good, in epoch seconds; only for items in the trash. */
    val expiresAt: Long? = null,
    /** Null for a file another app opened. */
    val file: FileDetails? = null,
    /** Null when Android doesn't say where the file is. */
    val place: FolderPlace? = null,
) {
    /** False for a file another app opened that isn't in the phone's library. */
    val inLibrary: Boolean get() = id != OUTSIDE_LIBRARY_ID

    companion object {
        const val OUTSIDE_LIBRARY_ID = -1L
    }
}

data class Album(
    val id: Long,
    val name: String,
    val items: List<MediaItem>,
) {
    val count: Int get() = items.size
    val cover: MediaItem? get() = items.firstOrNull()
    val isFavorites: Boolean get() = id == FAVORITES_ID
    val isRecent: Boolean get() = id == RECENT_ID
    /** The folder of the first item that has one; null for Favorites and Recent. */
    val place: FolderPlace? get() =
        if (isFavorites || isRecent) null else items.firstNotNullOfOrNull { it.place }

    companion object {
        const val FAVORITES_ID = Long.MIN_VALUE
        const val RECENT_ID = Long.MIN_VALUE + 2
    }
}
