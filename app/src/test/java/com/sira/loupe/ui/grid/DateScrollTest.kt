package com.sira.loupe.ui.grid

import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineEntry
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateScrollTest {

    private fun day(year: Int, month: Int = 1, day: Int = 1) = LocalDate.of(year, month, day)

    private fun item(dateTaken: Long?, dateAdded: Long = 0L) = MediaItem(
        id = 1L,
        contentUri = "content://media/1",
        isVideo = false,
        dateTaken = dateTaken,
        dateAdded = dateAdded,
        durationMs = 0L,
        width = 0,
        height = 0,
        bucketId = null,
        bucketName = null,
    )

    @Test
    fun `items take the date of the header above`() {
        val entries = listOf(
            TimelineEntry.Header(day(2025, 3), ""),
            TimelineEntry.Media(item(null), 0),
            TimelineEntry.Header(day(2024, 7), ""),
            TimelineEntry.Media(item(null), 1),
        )
        assertEquals(
            listOf(day(2025, 3), day(2025, 3), day(2024, 7), day(2024, 7)),
            DateScroll.timelineDates(entries),
        )
    }

    @Test
    fun `album items use the local day`() {
        val newYearUtc = 1_735_689_600_000L // 2025-01-01T00:00Z
        val items = listOf(item(newYearUtc), item(dateTaken = null, dateAdded = newYearUtc / 1000))
        assertEquals(
            listOf(day(2025), day(2025)),
            DateScroll.itemDates(items, ZoneOffset.UTC),
        )
        assertEquals(
            day(2024, 12, 31),
            DateScroll.itemDates(items, ZoneId.of("America/New_York")).first(),
        )
    }

    @Test
    fun `position and index match at both ends`() {
        assertEquals(0f, DateScroll.position(0, 200), 0f)
        assertEquals(1f, DateScroll.position(200, 200), 0f)
        assertEquals(0, DateScroll.index(0f, 200))
        assertEquals(200, DateScroll.index(1f, 200))
        assertEquals(50, DateScroll.index(DateScroll.position(50, 200), 200))
    }

    @Test
    fun `a grid that fits on screen stays at the top`() {
        assertEquals(0f, DateScroll.position(3, 0), 0f)
        assertEquals(0, DateScroll.index(1f, -4))
    }

    @Test
    fun `marks the start of each year`() {
        val dates = List(50) { day(2025) } + List(30) { day(2024) } + List(20) { day(2022) }
        assertEquals(
            listOf(
                DateScroll.YearMark(2025, 0f),
                DateScroll.YearMark(2024, 0.5f),
                DateScroll.YearMark(2022, 0.8f),
            ),
            DateScroll.yearMarks(dates, lastFirst = 100, minGap = 0.1f),
        )
    }

    @Test
    fun `leaves out years that would overlap`() {
        val dates = List(50) { day(2025) } + List(2) { day(2024) } + List(48) { day(2023) }
        val years = DateScroll.yearMarks(dates, lastFirst = 100, minGap = 0.1f).map { it.year }
        assertEquals(listOf(2025, 2024), years)
    }

    @Test
    fun `one year needs no marks`() {
        assertTrue(DateScroll.yearMarks(List(90) { day(2025) }, 80, 0.1f).isEmpty())
    }

    @Test
    fun `label is month and year`() {
        assertEquals("Mar 2023", DateScroll.label(day(2023, 3)))
    }
}
