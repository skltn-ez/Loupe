package com.sira.loupe.data

/** One MediaStore row, as named by a content URI from another app. */
data class MediaLink(val id: Long, val isVideo: Boolean) {

    companion object {
        /**
         * Reads content://media/<volume>/<images|video|file>[/media]/<id>. [isVideo]
         * decides for "file" URIs, which don't say. Null for anything else.
         */
        fun parse(authority: String?, path: List<String>, isVideo: Boolean): MediaLink? {
            if (authority != "media") return null
            val id = path.lastOrNull()?.toLongOrNull() ?: return null
            return when {
                path.size == 4 && path[1] == "images" && path[2] == "media" -> MediaLink(id, false)
                path.size == 4 && path[1] == "video" && path[2] == "media" -> MediaLink(id, true)
                path.size == 3 && path[1] == "file" -> MediaLink(id, isVideo)
                else -> null
            }
        }
    }
}
