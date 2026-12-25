package com.sira.loupe.data

/** The media list the viewer pages through, per docs/SPEC.md phase 2. */
sealed interface ViewerSource {
    data object All : ViewerSource
    data object Videos : ViewerSource
    /** One item that another app opened. */
    data object Opened : ViewerSource
    data class Album(val albumId: Long) : ViewerSource

    fun encode(): String = when (this) {
        All -> "all"
        Videos -> "videos"
        Opened -> "opened"
        is Album -> "album-$albumId"
    }

    val label: String
        get() = when (this) {
            All -> "All"
            Videos -> "Videos"
            Opened -> "Opened"
            is Album -> "Album $albumId"
        }

    companion object {
        fun decode(encoded: String): ViewerSource = when {
            encoded == "videos" -> Videos
            encoded == "opened" -> Opened
            encoded.startsWith("album-") ->
                Album(encoded.removePrefix("album-").toLongOrNull() ?: 0L)
            else -> All
        }
    }
}
