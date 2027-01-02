package com.sira.loupe.ui.grid

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import com.sira.loupe.data.MediaItem
import kotlin.math.roundToInt

/** Sizes in pixels, rounded so that every gap in a grid comes out the same width. */
class MosaicPixels(private val density: Float, private val dayHeight: Int = 0) {

    private val gap = px(MosaicLayout.GAP)

    private fun px(dp: Float) = (dp * density).roundToInt()

    // Each tile starts one gap after its neighbour ends and the last ones reach the edge.
    private fun start(dp: Float) = if (dp <= 0f) 0 else px(dp - MosaicLayout.GAP) + gap

    /** Where [tile] is in its row. */
    fun bounds(tile: MosaicTile): IntRect {
        val x = start(tile.x)
        val y = start(tile.y)
        return IntRect(
            left = x,
            top = y,
            right = maxOf(px(tile.x + tile.width), x + 1),
            bottom = maxOf(px(tile.y + tile.height), y + 1),
        )
    }

    /** The height of [row] with the space below it. */
    fun height(row: MosaicRow): Int = when (row) {
        is MosaicRow.Day -> dayHeight
        is MosaicRow.Photos -> px(row.height) + if (row.endsDay) px(DAY_SPACE) else gap
    }

    private companion object {
        const val DAY_SPACE = 8f
    }
}

/** The point of a photo that a pinch holds on to: a share of its height, or pixels beyond it. */
class PinchAnchor(val index: Int, private val share: Float, private val beyond: Float) {

    fun yIn(bounds: IntRect): Float = bounds.top + bounds.height * share + beyond

    companion object {
        /** The point [y] pixels below the top of a row whose photo [index] is at [bounds]. */
        fun at(index: Int, bounds: IntRect, y: Float): PinchAnchor {
            val inside = y.coerceIn(bounds.top.toFloat(), bounds.bottom.toFloat())
            return PinchAnchor(index, (inside - bounds.top) / bounds.height, y - inside)
        }
    }
}

/**
 * The part of a grid around the pinched photo, at one photo size. Heights count from the
 * anchor point, so frames of different sizes line up there.
 */
class PinchFrame private constructor(
    val tiles: List<Tile>,
    val days: List<Day>,
    /** Top of the title above the photos. Null when that is further away than the frame goes. */
    val titleTop: Float?,
    /** End of the grid with the space below it, or null in the same way. */
    val end: Float?,
    /** Top of the anchor's row. */
    val rowTop: Float,
    val held: Tile,
) {
    class Tile(val item: MediaItem, val bounds: Rect)

    class Day(val label: String, val top: Float, val items: List<MediaItem>)

    /** Where the anchor point ends up for a finger at [y], as a list stops at both ends. */
    fun place(y: Float, viewport: Float): Float {
        var at = y
        if (end != null) at = maxOf(at, viewport - end)
        if (titleTop != null) at = minOf(at, -titleTop)
        return at
    }

    companion object {
        /** The rows within [reach] pixels above and below the anchor point. */
        fun around(
            rows: List<MosaicRow>,
            anchor: PinchAnchor,
            pixels: MosaicPixels,
            reach: Float,
            titleHeight: Int,
            bottomSpace: Int,
        ): PinchFrame {
            val row = rows.indexOfFirst { row ->
                row is MosaicRow.Photos && row.tiles.any { it.index == anchor.index }
            }
            val heldTile = (rows[row] as MosaicRow.Photos).tiles.first { it.index == anchor.index }
            val rowTop = -anchor.yIn(pixels.bounds(heldTile))
            var first = row
            var top = rowTop
            while (first > 0 && top > -reach) top -= pixels.height(rows[--first])
            val tiles = mutableListOf<Tile>()
            val days = mutableListOf<Day>()
            var held: Tile? = null
            var next = first
            var y = top
            while (next < rows.size && (next <= row || y < reach)) {
                val at = rows[next++]
                when (at) {
                    is MosaicRow.Day -> days += Day(at.label, y, at.items)
                    is MosaicRow.Photos -> at.tiles.forEach { tile ->
                        val b = pixels.bounds(tile)
                        val bounds =
                            Rect(b.left.toFloat(), y + b.top, b.right.toFloat(), y + b.bottom)
                        tiles += Tile(tile.item, bounds)
                        if (tile.index == anchor.index) held = tiles.last()
                    }
                }
                y += pixels.height(at)
            }
            return PinchFrame(
                tiles = tiles,
                days = days,
                titleTop = if (first == 0) top - titleHeight else null,
                end = if (next == rows.size) y + bottomSpace else null,
                rowTop = rowTop,
                held = checkNotNull(held),
            )
        }
    }
}
