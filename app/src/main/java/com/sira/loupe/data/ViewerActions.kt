package com.sira.loupe.data

/** Pure helpers for viewer actions (share MIME, etc.). */
object ViewerActions {

    /** MIME type for ACTION_SEND: "video/ *"-style wildcard per media kind. */
    fun shareMime(isVideo: Boolean): String = if (isVideo) "video/*" else "image/*"
}
