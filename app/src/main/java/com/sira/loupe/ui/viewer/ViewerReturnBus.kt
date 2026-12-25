package com.sira.loupe.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.grid.MosaicState
import kotlinx.coroutines.flow.first

/** One-shot handoff: the viewer posts the item being viewed so the source
 *  grid can scroll it back into view on return. Keyed by [ViewerSource.encode];
 *  items are identified by [Favorites.keyFor] because positions shift. */
object ViewerReturnBus {
    private var pending: Pair<String, Long>? = null

    fun post(source: String, item: MediaItem) {
        pending = source to Favorites.keyFor(item)
    }

    fun peek(source: String): Long? = pending?.takeIf { it.first == source }?.second

    fun clear(source: String) {
        if (pending?.first == source) pending = null
    }
}

/**
 * Brings the item last seen in the viewer back into view, leaving the grid
 * alone if it is already fully visible. [content] is the grid's current list
 * and [positionOf] finds an item key in it (negative if absent).
 */
@Composable
fun ReturnToViewedItem(
    source: String,
    mosaic: MosaicState,
    content: Any?,
    positionOf: (key: Long) -> Int,
) {
    LaunchedEffect(source, content) {
        val viewed = ViewerReturnBus.peek(source) ?: return@LaunchedEffect
        val position = positionOf(viewed)
        if (position < 0) return@LaunchedEffect
        // Wait for the grid's first layout to know what is on screen.
        val layout = snapshotFlow { mosaic.list.layoutInfo }
            .first { it.visibleItemsInfo.isNotEmpty() }
        ViewerReturnBus.clear(source)
        val row = mosaic.listIndexOf(position)
        if (row < 0) return@LaunchedEffect
        val shown = layout.visibleItemsInfo.firstOrNull { it.index == row }
        val visibleEnd = layout.viewportEndOffset - layout.afterContentPadding
        val fullyVisible =
            shown != null && shown.offset >= 0 && shown.offset + shown.size <= visibleEnd
        // About a third down, clear of the top edge.
        if (!fullyVisible) mosaic.list.scrollToItem(row, -visibleEnd / 3)
    }
}
