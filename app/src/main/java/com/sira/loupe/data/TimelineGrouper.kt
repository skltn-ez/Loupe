package com.sira.loupe.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface TimelineEntry {
    val key: String

    data class Header(val date: LocalDate, val label: String) : TimelineEntry {
        override val key: String get() = "header-$date"
    }

    /** [index] is the position in the flat, newest-first media list for this source. */
    data class Media(val item: MediaItem, val index: Int) : TimelineEntry {
        override val key: String get() = "media-${Favorites.keyFor(item)}"
    }
}

object TimelineGrouper {

    private val sameYearFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val otherYearFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    /** Videos only, order preserved. */
    fun videosOnly(items: List<MediaItem>): List<MediaItem> = items.filter { it.isVideo }

    /**
     * Groups newest-first [items] into day sections. [now] and [zone] are injectable
     * for tests; production uses the device clock and time zone.
     */
    fun buildTimeline(
        items: List<MediaItem>,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<TimelineEntry> {
        val sorted = MediaGrouper.sortByNewest(items)
        val today = now.atZone(zone).toLocalDate()
        val result = mutableListOf<TimelineEntry>()
        var currentDate: LocalDate? = null
        sorted.forEachIndexed { index, item ->
            val date = Instant.ofEpochMilli(MediaGrouper.effectiveTimestamp(item))
                .atZone(zone)
                .toLocalDate()
            if (date != currentDate) {
                currentDate = date
                result += TimelineEntry.Header(date = date, label = dayLabel(date, today))
            }
            result += TimelineEntry.Media(item = item, index = index)
        }
        return result
    }

    fun dayLabel(date: LocalDate, today: LocalDate): String = when {
        date == today -> "Today"
        date == today.minusDays(1) -> "Yesterday"
        date.year == today.year -> date.format(sameYearFormat)
        else -> date.format(otherYearFormat)
    }
}
