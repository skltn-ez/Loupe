package com.sira.loupe.ui.grid

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.settings.PhotoSize
import com.sira.loupe.ui.components.MediaCell
import com.sira.loupe.ui.components.topEdgeFade
import com.sira.loupe.ui.selection.SelectionViewModel
import com.sira.loupe.ui.selection.dragToSelect
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import kotlin.math.roundToInt

/** Half a screen of rows is built before it scrolls in, and as much is kept behind. */
@OptIn(ExperimentalFoundationApi::class)
private val RowsKeptReady = LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.5f)

/** Items in the list before the first row: the screen's title. */
private const val TITLE_ITEMS = 1

/** The scroll position of a grid, and which photo is where in it. */
@Stable
class MosaicState internal constructor(val list: LazyListState) {

    var rows: List<MosaicRow> = emptyList()
        private set
    private var density = 1f
    private var layoutKey: Any? = null
    private var anchor: Anchor? = null

    private class Anchor(val uri: String, val offset: Int)

    internal fun update(newRows: List<MosaicRow>, newLayoutKey: Any, newDensity: Float) {
        density = newDensity
        if (newRows === rows) return
        // New sizes break into other rows: go on from the same photo.
        val kept = anchor ?: firstVisible().takeIf { layoutKey != null && layoutKey != newLayoutKey }
        anchor = null
        rows = newRows
        layoutKey = newLayoutKey
        if (kept != null) {
            val row = newRows.indexOfFirst { row ->
                row is MosaicRow.Photos && row.tiles.any { it.item.contentUri == kept.uri }
            }
            if (row >= 0) list.requestScrollToItem(row + TITLE_ITEMS, -kept.offset)
        }
    }

    /** Has the photo at [position] stay at its height in the next layout. */
    fun keepInPlace(position: Offset) {
        if (!atTop()) anchor = anchorAt(position.y) ?: firstVisible()
    }

    private fun atTop() = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0

    private fun firstVisible(): Anchor? = if (atTop()) null else anchorAt(0f)

    private fun anchorAt(y: Float): Anchor? {
        val visible = list.layoutInfo.visibleItemsInfo
        val photos = visible.filter { rowAt(it.index) is MosaicRow.Photos }
        val item = photos.firstOrNull { it.offset + it.size > y } ?: photos.lastOrNull()
        val row = item?.let { rowAt(it.index) } as? MosaicRow.Photos ?: return null
        return Anchor(row.tiles.first().item.contentUri, item.offset)
    }

    private fun rowAt(listIndex: Int): MosaicRow? = rows.getOrNull(listIndex - TITLE_ITEMS)

    /** Where the item at [index] of the flat list is in [list], or -1. */
    fun listIndexOf(index: Int): Int {
        val row = rows.indexOfFirst { row ->
            row is MosaicRow.Photos && row.tiles.any { it.index == index }
        }
        return if (row < 0) -1 else row + TITLE_ITEMS
    }

    /** Position in the flat list of the photo at [position], or null between photos. */
    fun itemAt(position: Offset): Int? {
        val hit = list.layoutInfo.visibleItemsInfo.firstOrNull {
            position.y >= it.offset && position.y < it.offset + it.size
        } ?: return null
        val row = rowAt(hit.index) as? MosaicRow.Photos ?: return null
        val x = position.x / density
        val y = (position.y - hit.offset) / density
        return row.tiles.firstOrNull {
            x >= it.x && x < it.x + it.width && y >= it.y && y < it.y + it.height
        }?.index
    }
}

/**
 * Breaks [content] into rows with [layout] and keeps the scroll position. Returns the
 * state and the rows; the rows change when the window's width or the photo size does.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> rememberMosaic(
    content: T,
    layout: (content: T, width: Float, size: PhotoSize) -> List<MosaicRow>,
): Pair<MosaicState, List<MosaicRow>> {
    val size = LocalSettings.current.photoSize
    val density = LocalDensity.current.density
    val width = LocalWindowInfo.current.containerSize.width / density
    val rows = remember(content, width, size) {
        if (width > 0f) layout(content, width, size) else emptyList()
    }
    val list = rememberLazyListState(cacheWindow = RowsKeptReady)
    val state = remember(list) { MosaicState(list) }
    SideEffect { state.update(rows, width to size, density) }
    return state to rows
}

/** A grid of photos at their real shapes under a [title] that scrolls away with them. */
@Composable
fun PhotoMosaic(
    mosaic: MosaicState,
    rows: List<MosaicRow>,
    items: List<MediaItem>,
    selection: SelectionViewModel,
    bottomSpace: Dp,
    onOpen: (MediaItem, GrowOrigin) -> Unit,
    modifier: Modifier = Modifier,
    onPhotoSize: ((PhotoSize) -> Unit)? = null,
    note: (MediaItem) -> String? = { null },
    title: @Composable () -> Unit,
) {
    val favorites by selection.favoriteKeys.collectAsState()
    LazyColumn(
        state = mosaic.list,
        contentPadding = PaddingValues(bottom = bottomSpace),
        modifier = modifier
            .fillMaxSize()
            .topEdgeFade { mosaic.list.scrolledFromTop() }
            .let { if (onPhotoSize != null) it.pinchToResize(mosaic, onPhotoSize) else it }
            .dragToSelect(mosaic, selection) { index ->
                items.getOrNull(index)?.let(Favorites::keyFor)
            },
    ) {
        item(key = "title", contentType = "title") { title() }
        items(rows, key = { it.key }, contentType = { it::class }) { row ->
            when (row) {
                is MosaicRow.Day -> DayHeader(row.label, Modifier.animateItem())
                is MosaicRow.Photos -> TileRow(row, Modifier.animateItem()) { tile ->
                    MediaCell(
                        item = tile.item,
                        onOpen = { from -> onOpen(tile.item, from) },
                        onSelect = { selection.toggle(tile.item) },
                        selected = selection.selectedOrNull(tile.item),
                        favorite = Favorites.keyFor(tile.item) in favorites,
                        note = note(tile.item),
                    )
                }
            }
        }
    }
}

/** Pixels scrolled from the top, or infinity once the title is gone. */
fun LazyListState.scrolledFromTop(): Float =
    if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else Float.POSITIVE_INFINITY

@Composable
private fun DayHeader(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 9.dp),
    ) {
        Text(
            text = label,
            style = LoupeType.day,
            color = LocalSkin.current.text,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** Places tiles on whole pixels, so every gap comes out the same width. */
@Composable
private fun TileRow(
    row: MosaicRow.Photos,
    modifier: Modifier = Modifier,
    tile: @Composable (MosaicTile) -> Unit,
) {
    Layout(
        content = { row.tiles.forEach { tile(it) } },
        modifier = modifier,
    ) { measurables, constraints ->
        fun px(dp: Float) = (dp * density).roundToInt()
        val gap = px(MosaicLayout.GAP)
        // Each tile starts one gap after its neighbour ends and the last ones reach the edge.
        fun start(dp: Float) = if (dp <= 0f) 0 else px(dp - MosaicLayout.GAP) + gap
        val placed = measurables.mapIndexed { i, measurable ->
            val t = row.tiles[i]
            val x = start(t.x)
            val y = start(t.y)
            measurable.measure(
                Constraints.fixed(
                    (px(t.x + t.width) - x).coerceAtLeast(1),
                    (px(t.y + t.height) - y).coerceAtLeast(1),
                ),
            ) to (x to y)
        }
        val height = px(row.height) + if (row.endsDay) 8.dp.roundToPx() else gap
        layout(constraints.maxWidth, height) {
            placed.forEach { (placeable, at) -> placeable.place(at.first, at.second) }
        }
    }
}
