package com.sira.loupe.ui.grid

import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineEntry
import com.sira.loupe.settings.PhotoSize
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MosaicLayoutTest {

    private val width = 360f

    private fun item(id: Int, w: Int, h: Int) = MediaItem(
        id = id.toLong(),
        contentUri = "content://media/$id",
        isVideo = false,
        dateTaken = null,
        dateAdded = 0L,
        durationMs = 0L,
        width = w,
        height = h,
        bucketId = null,
        bucketName = null,
    )

    private fun portraits(count: Int) = List(count) { item(it, 3000, 4000) }

    /** Landscape, portrait, square, very wide, very tall and unknown sizes in turn. */
    private fun mixed(count: Int) = List(count) {
        val (w, h) = listOf(
            4000 to 3000, 3000 to 4000, 1000 to 1000, 9000 to 500, 500 to 9000, 0 to 0,
        )[it % 6]
        item(it, w, h)
    }

    /** One header and its photos for each of [days], numbered on from day to day. */
    private fun entries(vararg days: Int): List<TimelineEntry> {
        var next = 0
        return days.flatMapIndexed { day, count ->
            val date = LocalDate.of(2026, 5, 20).minusDays(day.toLong())
            listOf(TimelineEntry.Header(date, "Day $day")) +
                List(count) { TimelineEntry.Media(item(next, 3000, 4000), next++) }
        }
    }

    private fun List<MosaicRow>.photos() = filterIsInstance<MosaicRow.Photos>()

    private fun List<MosaicRow>.indices() = photos().flatMap { row -> row.tiles.map { it.index } }

    private fun assertFillsWidth(row: MosaicRow.Photos) {
        assertEquals(0f, row.tiles.first().x, 0f)
        assertEquals(width, row.tiles.last().run { x + this.width }, 0.01f)
        row.tiles.zipWithNext { a, b ->
            assertEquals(MosaicLayout.GAP, b.x - (a.x + a.width), 0.01f)
        }
        row.tiles.forEach { assertEquals(row.height, it.height, 0f) }
    }

    @Test
    fun `rows fill the width with equal gaps at every size`() {
        for (size in PhotoSize.entries) {
            val rows = MosaicLayout.rows(mixed(25), width, size)
            assertEquals((0 until 25).toList(), rows.indices())
            rows.forEach(::assertFillsWidth)
        }
    }

    @Test
    fun `photos keep their shape`() {
        val row = MosaicLayout.rows(portraits(3), width, PhotoSize.Medium).single()
        row.tiles.forEach { assertEquals(0.75f, it.width / it.height, 0.001f) }
    }

    @Test
    fun `bigger sizes need more rows`() {
        val (small, medium, large) = listOf(PhotoSize.Small, PhotoSize.Medium, PhotoSize.Large)
            .map { MosaicLayout.rows(portraits(24), width, it).size }
        assertTrue(small < medium)
        assertTrue(medium < large)
    }

    @Test
    fun `large puts at most two in a row`() {
        val narrow = List(9) { item(it, 500, 9000) }
        assertTrue(MosaicLayout.rows(narrow, width, PhotoSize.Large).all { it.tiles.size <= 2 })
        assertTrue(MosaicLayout.rows(narrow, width, PhotoSize.Small).any { it.tiles.size > 2 })
    }

    @Test
    fun `an album starts with one big photo`() {
        val rows = MosaicLayout.album(listOf(item(0, 4000, 3000)) + portraits(5), width, PhotoSize.Small)
        assertEquals(1, rows.first().tiles.size)
        assertEquals(270f, rows.first().height, 0.01f)
        rows.forEach(::assertFillsWidth)
        assertEquals((0..5).toList(), rows.indices())
    }

    @Test
    fun `the big photo is never too flat or too tall`() {
        fun height(w: Int, h: Int) =
            MosaicLayout.album(listOf(item(0, w, h)), width, PhotoSize.Medium).single().height
        assertEquals(220f, height(9000, 500), 0f)
        assertEquals(400f, height(500, 9000), 0f)
    }

    @Test
    fun `timeline keeps days apart and photos in order`() {
        val rows = MosaicLayout.timeline(entries(4, 7, 5), width, PhotoSize.Medium)
        assertEquals(
            listOf("Day 0", "Day 1", "Day 2"),
            rows.filterIsInstance<MosaicRow.Day>().map { it.label },
        )
        assertEquals((0 until 16).toList(), rows.indices())
        // Only the last row of a day leaves room below it.
        rows.forEachIndexed { i, row ->
            if (row is MosaicRow.Photos) {
                assertEquals(i == rows.lastIndex || rows[i + 1] is MosaicRow.Day, row.endsDay)
            }
        }
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
    }

    @Test
    fun `first day starts big and the second side by side`() {
        val rows = MosaicLayout.timeline(entries(1, 3, 3), width, PhotoSize.Medium)
        val (big, side, plain) = rows.photos()
        assertEquals(1, big.tiles.size)
        assertFillsWidth(plain)

        val (first, upper, lower) = side.tiles
        assertEquals(side.height, first.height, 0f)
        assertEquals(first.width + MosaicLayout.GAP, upper.x, 0.01f)
        assertEquals(upper.x, lower.x, 0f)
        assertEquals(width, upper.x + upper.width, 0.01f)
        assertEquals(width, lower.x + lower.width, 0.01f)
        assertEquals(upper.height + MosaicLayout.GAP, lower.y, 0.01f)
        assertEquals(side.height, lower.y + lower.height, 0.01f)
    }

    @Test
    fun `a second day with two photos is a plain row`() {
        val row = MosaicLayout.timeline(entries(1, 2), width, PhotoSize.Medium).photos().last()
        assertEquals(2, row.tiles.size)
        assertFillsWidth(row)
    }

    @Test
    fun `unknown sizes are square and strips are cropped`() {
        assertEquals(1f, MosaicLayout.aspect(item(1, 0, 0)), 0f)
        assertEquals(1f, MosaicLayout.aspect(item(1, 4000, 0)), 0f)
        assertEquals(3f, MosaicLayout.aspect(item(1, 9000, 500)), 0f)
        assertEquals(0.4f, MosaicLayout.aspect(item(1, 500, 9000)), 0f)
    }

    @Test
    fun `nothing to show gives no rows`() {
        for (size in PhotoSize.entries) {
            assertTrue(MosaicLayout.rows(emptyList(), width, size).isEmpty())
            assertTrue(MosaicLayout.album(emptyList(), width, size).isEmpty())
            assertTrue(MosaicLayout.timeline(emptyList(), width, size).isEmpty())
        }
    }
}
