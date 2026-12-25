package com.sira.loupe.data

/** Pure helpers for the trash screen. */
object TrashInfo {

    private const val DAY_SECONDS = 86_400L

    /** Last trashed first: every item gets the same time, so that is the latest to expire. */
    fun sort(items: List<MediaItem>): List<MediaItem> =
        items.sortedWith(
            compareByDescending<MediaItem> { it.expiresAt ?: 0L }.thenByDescending { it.id },
        )

    /**
     * Days until [item] is deleted, a started one counting in full: 30 just after trashing,
     * 1 during the last 24 hours, 0 once due. Null if Android gave no date.
     */
    fun daysLeft(item: MediaItem, nowMs: Long): Int? {
        val seconds = (item.expiresAt ?: return null) - nowMs / 1000L
        return ((seconds + DAY_SECONDS - 1) / DAY_SECONDS).coerceAtLeast(0L).toInt()
    }
}
