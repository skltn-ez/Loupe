package com.sira.loupe.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineGrouperTest {

    private val kathmandu = ZoneId.of("Asia/Kathmandu") // UTC+05:45, no DST

    private fun item(
        id: Long,
        isVideo: Boolean = false,
        epochMilli: Long,
        dateAdded: Long = epochMilli / 1000L,
        bucketId: Long? = null,
    ) = MediaItem(
        id = id,
        contentUri = "content://media/$id",
        isVideo = isVideo,
        dateTaken = epochMilli,
        dateAdded = dateAdded,
        durationMs = 0L,
        width = 100,
        height = 100,
        bucketId = bucketId,
        bucketName = null,
    )

    private fun headers(entries: List<TimelineEntry>) =
        entries.filterIsInstance<TimelineEntry.Header>()

    private fun mediaEntries(entries: List<TimelineEntry>) =
        entries.filterIsInstance<TimelineEntry.Media>()

    @Test
    fun `item at 18_20Z belongs to next day in Kathmandu`() {
        // 2026-11-30T18:20Z = 2026-12-01 00:05 NPT
        val entries = TimelineGrouper.buildTimeline(
            items = listOf(item(1, epochMilli = Instant.parse("2026-11-30T18:20:00Z").toEpochMilli())),
            now = Instant.parse("2026-12-05T00:00:00Z"),
            zone = kathmandu,
        )
        val header = headers(entries).single()
        assertEquals(LocalDate.of(2026, 12, 1), header.date)
        assertEquals("1 Dec", header.label)
    }

    @Test
    fun `23_59 and 00_01 local fall in different days`() {
        // 2026-11-30T18:14Z = 23:59 NPT on Nov 30; 18:16Z = 00:01 NPT on Dec 1
        val entries = TimelineGrouper.buildTimeline(
            items = listOf(
                item(1, epochMilli = Instant.parse("2026-11-30T18:14:00Z").toEpochMilli()),
                item(2, epochMilli = Instant.parse("2026-11-30T18:16:00Z").toEpochMilli()),
            ),
            now = Instant.parse("2026-12-05T00:00:00Z"),
            zone = kathmandu,
        )
        val dates = headers(entries).map { it.date }
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 30)),
            dates,
        )
    }

    @Test
    fun `day labels cover today yesterday same-year and other-year`() {
        val now = Instant.parse("2026-11-30T12:00:00Z") // 17:45 NPT Nov 30
        val today = LocalDate.of(2026, 11, 30)
        val yesterday = LocalDate.of(2026, 11, 29)
        val sameYear = LocalDate.of(2026, 11, 28)
        val otherYear = LocalDate.of(2025, 11, 28)
        assertEquals("Today", TimelineGrouper.dayLabel(today, today))
        assertEquals("Yesterday", TimelineGrouper.dayLabel(yesterday, today))
        assertEquals("28 Nov", TimelineGrouper.dayLabel(sameYear, today))
        assertEquals("28 Nov 2025", TimelineGrouper.dayLabel(otherYear, today))
    }

    @Test
    fun `year boundary - item on 31 Dec is Yesterday when now is 1 Jan`() {
        val now = Instant.parse("2026-01-01T00:00:00Z")
        val jan1 = LocalDate.of(2026, 1, 1)
        val dec31 = LocalDate.of(2025, 12, 31)
        assertEquals("Yesterday", TimelineGrouper.dayLabel(dec31, jan1))
        // and via buildTimeline in UTC
        val entries = TimelineGrouper.buildTimeline(
            items = listOf(item(1, epochMilli = Instant.parse("2025-12-31T10:00:00Z").toEpochMilli())),
            now = now,
            zone = ZoneId.of("UTC"),
        )
        assertEquals("Yesterday", headers(entries).single().label)
    }

    @Test
    fun `videosOnly keeps only videos and preserves order`() {
        val items = listOf(
            item(1, isVideo = true, epochMilli = 3000L),
            item(2, isVideo = false, epochMilli = 2000L),
            item(3, isVideo = true, epochMilli = 1000L),
        )
        val videos = TimelineGrouper.videosOnly(items)
        assertEquals(listOf(1L, 3L), videos.map { it.id })
    }

    @Test
    fun `missing dateTaken falls back to dateAdded for grouping`() {
        // dateTaken = null -> epochMilli param unused; construct manually
        val fallback = MediaItem(
            id = 1,
            contentUri = "content://media/1",
            isVideo = false,
            dateTaken = null,
            dateAdded = Instant.parse("2026-11-30T10:00:00Z").epochSecond,
            durationMs = 0L,
            width = 100,
            height = 100,
            bucketId = null,
            bucketName = null,
        )
        val entries = TimelineGrouper.buildTimeline(
            items = listOf(fallback),
            now = Instant.parse("2026-12-05T00:00:00Z"),
            zone = ZoneId.of("UTC"),
        )
        val header = headers(entries).single()
        assertEquals(LocalDate.of(2026, 11, 30), header.date)
        assertEquals("30 Nov", header.label) // now is Dec 5, so not Today/Yesterday
    }

    @Test
    fun `media indices are positions in the flat sorted list`() {
        val entries = TimelineGrouper.buildTimeline(
            items = listOf(
                item(1, epochMilli = 1000L),
                item(2, epochMilli = 3000L),
                item(3, epochMilli = 2000L),
            ),
            now = Instant.ofEpochMilli(4000L),
            zone = ZoneId.of("UTC"),
        )
        val indices = mediaEntries(entries).map { it.index }
        assertEquals(listOf(0, 1, 2), indices)
        assertEquals(listOf(2L, 3L, 1L), mediaEntries(entries).map { it.item.id })
    }

    @Test
    fun `empty input produces no entries`() {
        assertTrue(TimelineGrouper.buildTimeline(emptyList()).isEmpty())
    }
}
