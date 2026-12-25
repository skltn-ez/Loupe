package com.sira.loupe.ui.player

import com.sira.loupe.data.MediaItem

/** The videos of a grid, in its order. */
data class VideoQueue(private val videos: List<MediaItem> = emptyList()) {

    /** The video [by] places after the one at [uri], or null past either end. */
    fun neighbour(uri: String?, by: Int): MediaItem? {
        val at = videos.indexOfFirst { it.contentUri == uri }
        return if (at < 0) null else videos.getOrNull(at + by)
    }

    companion object {
        fun of(items: List<MediaItem>) = VideoQueue(items.filter { it.isVideo })
    }
}
