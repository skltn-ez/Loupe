package com.sira.loupe.data

/** Which albums can be picked and merged, and into which one. Pure Kotlin. */
object AlbumMerge {

    /** Only folders on the phone can take others: not Recent, Favorites or albums without a place. */
    fun canPick(album: Album): Boolean =
        album.place != null && !album.isFavorites && !album.isRecent

    /** Every item of [picked] that would move into [target]'s place. */
    fun movedItems(picked: List<Album>, target: Album): List<MediaItem> {
        val to = target.place ?: return emptyList()
        return AlbumMove.toMove(picked.flatMap { it.items }, to)
    }

    /** True when every item that would move can go into [target]'s place. */
    fun canKeep(picked: List<Album>, target: Album): Boolean {
        val to = target.place ?: return false
        if (!canPick(target)) return false
        return movedItems(picked, target).all { AlbumMove.canMove(it, to) }
    }

    /** Why [target] can't be kept, or null when it can. */
    fun reasonNotKept(picked: List<Album>, target: Album): String? {
        if (canKeep(picked, target)) return null
        val volume = target.place?.volume
        val otherStorage = picked.mapNotNull { it.place?.volume }.any { it != volume }
        return if (otherStorage) {
            "Can't be kept: other storage"
        } else {
            "Can't be kept: Android doesn't allow it"
        }
    }

    /** The possible target with the most items; the first of them on a tie. Null if none. */
    fun firstChoice(picked: List<Album>): Album? =
        picked.filter { canKeep(picked, it) }.maxByOrNull { it.count }
}
