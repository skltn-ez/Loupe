package com.sira.loupe.data

import com.sira.loupe.data.favorites.FavoriteEntity

/**
 * Pure favorites logic: per-item keys, the Favorites album, and keeping hearts on
 * their files when Android gives those new ids.
 */
object Favorites {

    /**
     * MediaStore row ids are only unique per table (images vs videos), so the
     * favorites key packs the video flag into the low bit.
     */
    fun keyFor(item: MediaItem): Long =
        item.id * 2L + (if (item.isVideo) 1L else 0L)

    private fun isVideo(key: Long): Boolean = key and 1L == 1L

    /**
     * The pinned Favorites album: the [items] (already newest-first) whose key is in [keys].
     * A heart without an item is only left out: its file may be on a memory card that is out,
     * or hidden from Loupe.
     */
    fun album(keys: Set<Long>, items: List<MediaItem>) = Album(
        id = Album.FAVORITES_ID,
        name = "Favorites",
        items = items.filter { keyFor(it) in keys },
    )

    /** The heart [from] becomes [to], or goes if that is null. */
    data class Change(val from: FavoriteEntity, val to: FavoriteEntity?)

    /**
     * What to change so that [hearts] stay on their files among [items]:
     * - A heart whose id is gone, or now belongs to another file, moves to the item with the
     *   very same file details. That happens after Android builds its media list anew.
     *   If that item was given a heart of its own meanwhile, the old one goes.
     * - The details of all others are brought up to date.
     *
     * Hearts that match nothing stay as they are.
     */
    fun follow(hearts: List<FavoriteEntity>, items: List<MediaItem>): List<Change> {
        if (hearts.isEmpty()) return emptyList()
        val keys = hearts.mapTo(HashSet()) { it.mediaId }
        val byKey = HashMap<Long, MediaItem>()
        for (item in items) keyFor(item).let { if (it in keys) byKey[it] = item }

        val changes = mutableListOf<Change>()
        val lost = mutableListOf<FavoriteEntity>()
        for (heart in hearts) {
            val item = byKey[heart.mediaId]
            when {
                item == null || !isSameFile(heart.file, item.file) -> lost += heart
                item.file != null && item.file != heart.file ->
                    changes += Change(heart, heart.copy(file = item.file))
            }
        }

        val wanted = lost.mapNotNullTo(HashSet()) { it.file }
        if (wanted.isEmpty()) return changes
        val byFile = items.filter { it.file in wanted }.associateBy { it.file to it.isVideo }
        val placed = keys - lost.mapTo(HashSet()) { it.mediaId }
        val moves = HashMap<FavoriteEntity, Long>()
        for (heart in lost) {
            val found = byFile[heart.file to isVideo(heart.mediaId)] ?: continue
            val key = keyFor(found)
            if (key in placed) changes += Change(heart, null) else moves[heart] = key
        }
        return changes + withoutCollisions(moves, keys)
            .map { (heart, key) -> Change(heart, heart.copy(mediaId = key)) }
    }

    /** Ids may trade places, but no heart takes the place of one that stays. */
    private fun withoutCollisions(
        moves: Map<FavoriteEntity, Long>,
        keys: Set<Long>,
    ): Map<FavoriteEntity, Long> {
        val staying = keys - moves.keys.mapTo(HashSet()) { it.mediaId }
        val free = moves.filterValues { it !in staying }
        return if (free.size == moves.size) moves else withoutCollisions(free, keys)
    }

    /**
     * Files keep their id when they are edited, renamed or moved, but not all of that at once.
     * Hearts from before Loupe kept details have none, so their id has to do.
     */
    private fun isSameFile(known: FileDetails?, now: FileDetails?): Boolean =
        known == null || now == null ||
            (known.name == now.name && known.folder == now.folder) ||
            (known.size == now.size && known.modifiedAt == now.modifiedAt)
}
