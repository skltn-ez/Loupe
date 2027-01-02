package com.sira.loupe.ui.grid

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.settings.PhotoSize
import com.sira.loupe.ui.components.LocalIsScrolling
import com.sira.loupe.ui.components.MediaCell
import com.sira.loupe.ui.components.SelectionMark
import com.sira.loupe.ui.components.topEdgeFade
import com.sira.loupe.ui.selection.SelectionViewModel
import com.sira.loupe.ui.selection.dragToSelect
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    /** The size the rows are laid out for. */
    var size = PhotoSize.Medium
        private set
    private var layouts: Map<PhotoSize, Lazy<List<MosaicRow>>> = emptyMap()
    private var density = 1f
    private var layoutKey: Any? = null
    private var anchor: Anchor? = null

    private class Anchor(val uri: String, val offset: Int)

    /** A photo and the point of it under the fingers. */
    class Hold(val anchor: PinchAnchor, val uri: String)

    internal fun update(
        newLayouts: Map<PhotoSize, Lazy<List<MosaicRow>>>,
        newSize: PhotoSize,
        newRows: List<MosaicRow>,
        newLayoutKey: Any,
        newDensity: Float,
    ) {
        density = newDensity
        layouts = newLayouts
        size = newSize
        if (newRows === rows) return
        // New sizes break into other rows: go on from the same photo.
        val kept = anchor ?: firstVisible().takeIf { layoutKey != null && layoutKey != newLayoutKey }
        anchor = null
        rows = newRows
        layoutKey = newLayoutKey
        if (kept != null) scrollTo(kept)
    }

    private fun scrollTo(kept: Anchor) {
        val row = rows.indexOfFirst { row ->
            row is MosaicRow.Photos && row.tiles.any { it.item.contentUri == kept.uri }
        }
        if (row >= 0) list.requestScrollToItem(row + TITLE_ITEMS, -kept.offset)
    }

    /** The rows this grid has at [size]. */
    fun rowsAt(size: PhotoSize): List<MosaicRow> = layouts[size]?.value.orEmpty()

    /** Puts the row of [uri] at [offset] from the top, once the grid has [atSize]. */
    fun goTo(uri: String, offset: Int, atSize: PhotoSize) {
        val target = Anchor(uri, offset)
        if (atSize == size) scrollTo(target) else anchor = target
    }

    /** The photo at [position], or else the nearest one on screen. */
    fun nearestPhoto(position: Offset, pixels: MosaicPixels): Hold? {
        val visible = list.layoutInfo.visibleItemsInfo.filter { rowAt(it.index) is MosaicRow.Photos }
        val hit = visible.minByOrNull { distance(position.y, it.offset, it.offset + it.size) }
        val row = hit?.let { rowAt(it.index) } as? MosaicRow.Photos ?: return null
        val y = position.y - hit.offset
        val tile = row.tiles.minBy {
            val bounds = pixels.bounds(it)
            distance(position.x, bounds.left, bounds.right) + distance(y, bounds.top, bounds.bottom)
        }
        return Hold(PinchAnchor.at(tile.index, pixels.bounds(tile), y), tile.item.contentUri)
    }

    private fun distance(at: Float, from: Int, to: Int): Float =
        maxOf(from - at, at - to, 0f)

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
    val layouts = remember(content, width) {
        PhotoSize.entries.associateWith {
            lazy { if (width > 0f) layout(content, width, it) else emptyList() }
        }
    }
    val rows = layouts.getValue(size).value
    // The other sizes, ready for a pinch.
    LaunchedEffect(layouts) {
        withContext(Dispatchers.Default) { layouts.values.forEach { it.value } }
    }
    val list = rememberLazyListState(cacheWindow = RowsKeptReady)
    val state = remember(list) { MosaicState(list) }
    SideEffect { state.update(layouts, size, rows, width to size, density) }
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
    val pinch = rememberGridPinch(mosaic)
    val isMoving = remember(mosaic, pinch) {
        { mosaic.list.isScrollInProgress || pinch.isActive }
    }
    val titleLayer = rememberGraphicsLayer()
    var titleHeight by remember { mutableIntStateOf(0) }
    val pixels = mosaicPixels()
    val bottomPixels = with(LocalDensity.current) { bottomSpace.roundToPx() }
    SideEffect {
        pinch.grid = { PinchGrid(pixels, titleHeight, bottomPixels) }
        pinch.onPhotoSize = onPhotoSize ?: {}
    }
    LazyColumn(
        state = mosaic.list,
        contentPadding = PaddingValues(bottom = bottomSpace),
        modifier = modifier
            .fillMaxSize()
            .topEdgeFade { pinch.scrolledFromTop() }
            .let { if (onPhotoSize != null) it.pinchToResize(pinch) else it }
            .dragToSelect(mosaic, selection) { index ->
                items.getOrNull(index)?.let(Favorites::keyFor)
            }
            .pinchDrawing(pinch, titleLayer, selection, favorites),
    ) {
        item(key = "title", contentType = "title") {
            Box(
                Modifier
                    .onSizeChanged { titleHeight = it.height }
                    // Kept for a pinch, which draws it above the photos.
                    .drawWithContent {
                        titleLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(titleLayer)
                    },
            ) { title() }
        }
        items(rows, key = { it.key }, contentType = { it::class }) { row ->
            // The new rows are where a pinch left the photos: they appear without a fade.
            val motion = if (pinch.isActive) Modifier else Modifier.animateItem()
            when (row) {
                is MosaicRow.Day -> DayHeader(row, selection, motion)
                is MosaicRow.Photos -> TileRow(row, motion) { tile ->
                    CompositionLocalProvider(LocalIsScrolling provides isMoving) {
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
}

/** Pixels scrolled from the top, or infinity once the title is gone. */
fun LazyListState.scrolledFromTop(): Float =
    if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else Float.POSITIVE_INFINITY

internal val DayTop = 12.dp
private val DayBottom = 9.dp

/** How far a day's label makes way for its mark. */
internal val DayIndent = 34.dp

@Composable
private fun rememberGridPinch(mosaic: MosaicState): GridPinch {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    return remember(mosaic) { GridPinch(mosaic, scope) { PinchImages(context, it) } }
}

@Composable
private fun mosaicPixels(): MosaicPixels {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val style = LocalTextStyle.current.merge(LoupeType.day)
    return remember(density, measurer, style) {
        val text = measurer.measure("Today", style).size.height
        val space = with(density) { DayTop.roundToPx() + DayBottom.roundToPx() }
        MosaicPixels(density.density, dayHeight = text + space)
    }
}

@Composable
private fun DayHeader(day: MosaicRow.Day, selection: SelectionViewModel, modifier: Modifier = Modifier) {
    val selected by remember(day, selection) {
        derivedStateOf { selection.allSelectedOrNull(day.items) }
    }
    val haptics = LocalHapticFeedback.current
    val isPicking = selected != null
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            // A long press picks the day, as it picks a photo; then taps do.
            .pointerInput(day, selection, isPicking) {
                detectTapGestures(
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        selection.toggleAll(day.items)
                    },
                    onTap = { if (isPicking) selection.toggleAll(day.items) },
                )
            }
            .semantics(mergeDescendants = true) {
                selected?.let { toggleableState = ToggleableState(it) }
                onLongClick("Select day") {
                    selection.toggleAll(day.items)
                    true
                }
                if (isPicking) {
                    onClick {
                        selection.toggleAll(day.items)
                        true
                    }
                }
            }
            .padding(start = 16.dp, top = DayTop, end = 16.dp, bottom = DayBottom),
    ) {
        // Taller than the text, but it doesn't make the row taller: a pinch draws it at this height.
        selected?.let {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterStart) {
                SelectionMark(it, Modifier.wrapContentHeight(unbounded = true))
            }
        }
        Text(
            text = day.label,
            style = LoupeType.day,
            color = LocalSkin.current.text,
            modifier = Modifier
                .padding(start = if (isPicking) DayIndent else 0.dp)
                .semantics { heading() },
        )
    }
}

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
        val pixels = MosaicPixels(density)
        val placed = measurables.mapIndexed { i, measurable ->
            val bounds = pixels.bounds(row.tiles[i])
            measurable.measure(Constraints.fixed(bounds.width, bounds.height)) to bounds.topLeft
        }
        layout(constraints.maxWidth, pixels.height(row)) {
            placed.forEach { (placeable, at) -> placeable.place(at) }
        }
    }
}
