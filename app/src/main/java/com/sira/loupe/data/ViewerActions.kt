package com.sira.loupe.data

/** Pure helpers for viewer and selection actions. */
object ViewerActions {

    /** More links than this may not fit in the message Android passes between apps. */
    const val MAX_SHARED = 500

    /** Android's own limit for one trash request. */
    const val MAX_TRASHED = 2000

    /** MIME type for sharing: "video/ *"-style wildcard, or any type for a mix. */
    fun shareMime(items: List<MediaItem>): String = when {
        items.all { it.isVideo } -> "video/*"
        items.none { it.isVideo } -> "image/*"
        else -> "*/*"
    }
}
