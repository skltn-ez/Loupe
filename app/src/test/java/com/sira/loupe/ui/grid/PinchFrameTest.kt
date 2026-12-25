package com.sira.loupe.ui.grid

import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineEntry
import com.sira.loupe.settings.PhotoSize
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinchFrameTest {

    private val density = 2.8125f
    private val pixels = MosaicPixels(density, dayHeight = 115)
    private val viewport = 2200f

    private fun item(id: Int): MediaItem {
        val (w, h) = listOf(4000 to 3000, 3000 to 4000, 1080 to 2340, 1920 to 1080)[id * 7 % 4]
        return MediaItem(
            id = id.toLong(), contentUri = "content://media/$id", isVideo = false,
            dateTaken = null, dateAdded = 0L, durationMs = 0L, width = w, height = h,
            bucketId = null, bucketName = null,
        )
    }

    private val entries: List<TimelineEntry> = buildList {
        var next = 0
        repeat(40) { day ->
            val date = LocalDate.of(2026, 5, 20).minusDays(day.toLong())
            add(TimelineEntry.Header(date, "Day $day"))
            repeat(1 + day * 5 % 9) { add(TimelineEntry.Media(item(next), next++)) }
        }
    }
    private val count = entries.count { it is TimelineEntry.Media }
    private val rows = PhotoSize.entries.map { MosaicLayout.timeline(entries, 384f, it) }

    private fun frames(index: Int, share: Float = 0.5f) = rows.map {
        PinchFrame.around(
            it, PinchAnchor(index, share, beyond = 0f), pixels,
            reach = viewport, titleHeight = 300, bottomSpace = 290,
        )
    }

    /** Where every photo is when the list has scrolled the row of [index] to [rowTop]. */
    private fun listed(rows: List<MosaicRow>, index: Int, rowTop: Float): Map<Int, Float> {
        val at = rows.indexOfFirst { row ->
            row is MosaicRow.Photos && row.tiles.any { it.index == index }
        }
        var y = rowTop - rows.take(at).sumOf(pixels::height)
        return buildMap {
            for (row in rows) {
                if (row is MosaicRow.Photos) {
                    row.tiles.forEach { put(it.index, y + pixels.bounds(it).top) }
                }
                y += pixels.height(row)
            }
        }
    }

    @Test
    fun `every frame matches the list at that size`() {
        val index = count / 2
        frames(index, share = 0.4f).forEachIndexed { size, frame ->
            val list = listed(rows[size], index, frame.rowTop)
            for (tile in frame.tiles) {
                assertEquals(list.getValue(tile.item.id.toInt()), tile.bounds.top, 0.01f)
            }
        }
    }

    @Test
    fun `the held point stays under the finger at every size`() {
        for (frame in frames(count / 2, share = 0.25f)) {
            assertEquals((count / 2).toLong(), frame.held.item.id)
            assertEquals(0f, frame.held.bounds.top + frame.held.bounds.height * 0.25f, 0.01f)
            assertEquals(900f, frame.place(900f, viewport), 0f)
        }
    }

    @Test
    fun `frames cover the whole screen wherever the finger is`() {
        for (frame in frames(count / 2)) {
            val tops = frame.tiles.map { it.bounds.top } + frame.days.map { it.top }
            assertTrue(tops.min() <= -viewport)
            // The last row may be a day's header, after the space that ends the day before.
            assertTrue(frame.tiles.maxOf { it.bounds.bottom } >= viewport - 115f - 23f)
            assertNull(frame.titleTop)
            assertNull(frame.end)
        }
    }

    @Test
    fun `the first photos stay below the title and the last above the bottom`() {
        for (frame in frames(0)) {
            assertEquals(0f, frame.place(2000f, viewport) + checkNotNull(frame.titleTop), 0.01f)
        }
        for (frame in frames(count - 1)) {
            assertEquals(viewport, frame.place(0f, viewport) + checkNotNull(frame.end), 0.01f)
        }
    }

    @Test
    fun `a finger beside a photo keeps its distance`() {
        val bounds = pixels.bounds(MosaicTile(0, item(0), 0f, 0f, 100f, 100f))
        val below = PinchAnchor.at(0, bounds, bounds.bottom + 12f)
        assertEquals(bounds.bottom + 12f, below.yIn(bounds), 0.01f)
        val inside = PinchAnchor.at(0, bounds, 50f)
        assertEquals(50f, inside.yIn(bounds), 0.01f)
    }
}
