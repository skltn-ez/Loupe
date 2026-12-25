package com.sira.loupe.ui.grid

import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Where the date handle sits and what it points at. Positions run from 0 (top) to 1. */
object DateScroll {

    data class YearMark(val year: Int, val position: Float)

    private val monthFormat = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)

    /** The day of every grid position, headers included. */
    fun timelineDates(entries: List<TimelineEntry>): List<LocalDate> {
        var date = LocalDate.ofEpochDay(0)
        return entries.map { entry ->
            if (entry is TimelineEntry.Header) date = entry.date
            date
        }
    }

    fun itemDates(
        items: List<MediaItem>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<LocalDate> = items.map {
        Instant.ofEpochMilli(MediaGrouper.effectiveTimestamp(it)).atZone(zone).toLocalDate()
    }

    /** E.g. "Mar 2023". */
    fun label(date: LocalDate): String = date.format(monthFormat)

    /** [lastFirst] is the first item on screen once the grid is scrolled to its end. */
    fun position(firstVisible: Int, lastFirst: Int): Float =
        if (lastFirst <= 0) 0f else (firstVisible.toFloat() / lastFirst).coerceIn(0f, 1f)

    fun index(position: Float, lastFirst: Int): Int =
        (position.coerceIn(0f, 1f) * lastFirst.coerceAtLeast(0)).roundToInt()

    /**
     * Where each year starts, newest first. Years closer than [minGap] to the one above
     * are left out so labels never overlap, and a single year needs no marks.
     */
    fun yearMarks(dates: List<LocalDate>, lastFirst: Int, minGap: Float): List<YearMark> {
        val marks = mutableListOf<YearMark>()
        var year: Int? = null
        dates.forEachIndexed { index, date ->
            if (date.year == year) return@forEachIndexed
            year = date.year
            if (index > lastFirst) return@forEachIndexed
            val position = position(index, lastFirst)
            if (marks.isEmpty() || position - marks.last().position >= minGap) {
                marks += YearMark(date.year, position)
            }
        }
        return if (marks.size > 1) marks else emptyList()
    }
}
