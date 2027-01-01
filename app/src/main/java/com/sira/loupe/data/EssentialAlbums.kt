package com.sira.loupe.data

/**
 * Which albums Pictures and Videos show. The albums left out are the ones that are remembered,
 * so a new album shows until it is switched off.
 */
object EssentialAlbums {

    /** [items] without those in a [hidden] album, order preserved. */
    fun shown(items: List<MediaItem>, hidden: Set<Long>): List<MediaItem> =
        if (hidden.isEmpty()) items else items.filterNot { MediaGrouper.albumId(it) in hidden }

    /** Albums that can be switched off: not Recent and Favorites, which only collect from others. */
    fun choices(albums: List<Album>): List<Album> =
        albums.filterNot { it.isRecent || it.isFavorites }

    /** [hidden] after switching one album. */
    fun set(hidden: Set<Long>, albumId: Long, essential: Boolean): Set<Long> =
        if (essential) hidden - albumId else hidden + albumId

    /**
     * [hidden] after switching all of [albums]. Albums that are away, such as those on a memory
     * card that is out, stay as they were.
     */
    fun setAll(hidden: Set<Long>, albums: List<Album>, essential: Boolean): Set<Long> {
        val ids = albums.mapTo(HashSet()) { it.id }
        return if (essential) hidden - ids else hidden + ids
    }
}
