package com.sira.loupe.ui.grid

import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineEntry
import com.sira.loupe.settings.PhotoSize
import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.min

/** One full-width strip of a grid, laid out in dp. */
sealed interface MosaicRow {
    val key: String

    /** [items] are all of that day's. */
    data class Day(
        val date: LocalDate,
        val label: String,
        val items: List<MediaItem> = emptyList(),
    ) : MosaicRow {
        override val key: String get() = "day-$date"
    }

    /** [tiles] placed within [height]; [endsDay] leaves some room before the next day. */
    data class Photos(
        val tiles: List<MosaicTile>,
        val height: Float,
        val endsDay: Boolean = false,
    ) : MosaicRow {
        override val key: String get() = "row-${tiles.first().item.contentUri}"
    }
}

/** [index] is the item's position in the flat list the grid shows. */
data class MosaicTile(
    val index: Int,
    val item: MediaItem,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
)

/** Lays photos out at their real shapes, [GAP] apart, filling the width. */
object MosaicLayout {

    const val GAP = 1f

    /** How a day starts: a photo across the width, one beside two stacked ones, or plain rows. */
    private enum class Lead { Big, Side, None }

    /** The first day starts big; after that every other day starts with a side-by-side. */
    fun timeline(entries: List<TimelineEntry>, width: Float, size: PhotoSize): List<MosaicRow> {
        val rows = mutableListOf<MosaicRow>()
        var day = 0
        var start = 0
        while (start < entries.size) {
            val header = entries[start] as? TimelineEntry.Header
            val first = if (header == null) start else start + 1
            var end = first
            while (end < entries.size && entries[end] is TimelineEntry.Media) end++
            val media = entries.subList(first, end).map { it as TimelineEntry.Media }
            val items = media.map { it.item }
            if (header != null) rows += MosaicRow.Day(header.date, header.label, items)
            if (media.isNotEmpty()) {
                val lead = when {
                    day == 0 -> Lead.Big
                    day % 2 == 1 -> Lead.Side
                    else -> Lead.None
                }
                val photos = place(items, media.first().index, lead, width, size)
                rows += photos.dropLast(1)
                rows += photos.last().copy(endsDay = true)
                day++
            }
            start = maxOf(end, start + 1)
        }
        return rows
    }

    fun album(items: List<MediaItem>, width: Float, size: PhotoSize): List<MosaicRow.Photos> =
        place(items, 0, Lead.Big, width, size)

    /** Rows only, e.g. for the preview in settings. */
    fun rows(items: List<MediaItem>, width: Float, size: PhotoSize): List<MosaicRow.Photos> =
        place(items, 0, Lead.None, width, size)

    /** Width to height. Unknown sizes count as square and long strips are cropped a little. */
    fun aspect(item: MediaItem): Float =
        if (item.width > 0 && item.height > 0) {
            (item.width.toFloat() / item.height).coerceIn(0.4f, 3f)
        } else {
            1f
        }

    private fun place(
        items: List<MediaItem>,
        firstIndex: Int,
        lead: Lead,
        width: Float,
        size: PhotoSize,
    ): List<MosaicRow.Photos> {
        val rows = mutableListOf<MosaicRow.Photos>()
        var next = 0
        if (lead == Lead.Big && items.isNotEmpty()) {
            val height = (width / aspect(items[0])).coerceIn(220f, 400f)
            rows += MosaicRow.Photos(
                listOf(MosaicTile(firstIndex, items[0], 0f, 0f, width, height)),
                height,
            )
            next = 1
        } else if (lead == Lead.Side && items.size > 2) {
            rows += side(items, firstIndex, width)
            next = 3
        }
        breakIntoRows(items, next, width, size).forEach { (from, to) ->
            rows += row(items, from, to, firstIndex, width)
        }
        return rows
    }

    /** One photo with two stacked ones beside it. */
    private fun side(items: List<MediaItem>, firstIndex: Int, width: Float): MosaicRow.Photos {
        val first = aspect(items[0])
        val upper = 1f / aspect(items[1])
        val lower = 1f / aspect(items[2])
        val stack = 1f / (upper + lower)
        val height = ((width - GAP + GAP * stack) / (first + stack)).coerceIn(220f, 340f)
        val stackWidth = ((height - GAP) * stack).coerceIn(110f, 190f)
        val firstWidth = width - GAP - stackWidth
        val upperHeight = (height - GAP) * upper / (upper + lower)
        val x = firstWidth + GAP
        return MosaicRow.Photos(
            listOf(
                MosaicTile(firstIndex, items[0], 0f, 0f, firstWidth, height),
                MosaicTile(firstIndex + 1, items[1], x, 0f, stackWidth, upperHeight),
                MosaicTile(
                    firstIndex + 2, items[2], x, upperHeight + GAP,
                    stackWidth, height - GAP - upperHeight,
                ),
            ),
            height,
        )
    }

    /** The split of the items from [start] on whose row heights stay closest to the target. */
    private fun breakIntoRows(
        items: List<MediaItem>,
        start: Int,
        width: Float,
        size: PhotoSize,
    ): List<Pair<Int, Int>> {
        val count = items.size - start
        val cost = FloatArray(count + 1) { if (it == 0) 0f else Float.POSITIVE_INFINITY }
        val rowStart = IntArray(count + 1)
        for (end in 1..count) {
            var aspects = 0f
            for (from in end - 1 downTo maxOf(0, end - size.maxPerRow)) {
                aspects += aspect(items[start + from])
                val height = (width - GAP * (end - from - 1)) / aspects
                val miss = ln(height / size.rowHeight)
                val total = cost[from] + miss * miss
                if (total < cost[end]) {
                    cost[end] = total
                    rowStart[end] = from
                }
            }
        }
        val rows = ArrayDeque<Pair<Int, Int>>()
        var end = count
        while (end > 0) {
            rows.addFirst(start + rowStart[end] to start + end)
            end = rowStart[end]
        }
        return rows
    }

    private fun row(
        items: List<MediaItem>,
        from: Int,
        to: Int,
        firstIndex: Int,
        width: Float,
    ): MosaicRow.Photos {
        val photos = width - GAP * (to - from - 1)
        val aspects = (from until to).sumOf { aspect(items[it]).toDouble() }.toFloat()
        val height = min(photos / aspects, 300f)
        var x = 0f
        val tiles = (from until to).map { i ->
            val tileWidth = photos * aspect(items[i]) / aspects
            MosaicTile(firstIndex + i, items[i], x, 0f, tileWidth, height)
                .also { x += tileWidth + GAP }
        }
        return MosaicRow.Photos(tiles, height)
    }
}
