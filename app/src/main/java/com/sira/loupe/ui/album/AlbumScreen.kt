package com.sira.loupe.ui.album

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sira.loupe.R
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.data.MediaItem
import com.sira.loupe.settings.PhotoSize
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.AlbumTitle
import com.sira.loupe.ui.components.BackButton
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.GlassScreen
import com.sira.loupe.ui.components.SelectionHeader
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.grid.DateHandle
import com.sira.loupe.ui.grid.DateScroll
import com.sira.loupe.ui.grid.MosaicLayout
import com.sira.loupe.ui.grid.PhotoMosaic
import com.sira.loupe.ui.grid.rememberMosaic
import com.sira.loupe.ui.selection.SelectionActions
import com.sira.loupe.ui.selection.rememberSelection
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.viewer.ReturnToViewedItem

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlbumScreen(
    viewModel: AlbumViewModel,
    onBack: () -> Unit,
    onOpenItem: (MediaItem, GrowOrigin) -> Unit,
    onPhotoSize: (PhotoSize) -> Unit,
    onCleanUp: () -> Unit,
    returnKey: String,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val album = state.album
    val items = album?.items.orEmpty()
    val (mosaic, rows) = rememberMosaic(items, MosaicLayout::album)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    ReturnToViewedItem(returnKey, mosaic, rows) { key ->
        items.indexOfFirst { Favorites.keyFor(it) == key }
    }

    // The album disappears once its last item is trashed or moved.
    LaunchedEffect(state.notFound) {
        if (state.notFound) onBack()
    }

    val dates = remember(rows) { DateScroll.rowDates(rows) }
    val selection = rememberSelection(items)
    val bottomInset = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    GlassScreen(
        modifier = modifier,
        overlay = {
            if (selection.isActive) {
                SelectionHeader(
                    text = Labels.selected(selection.keys.size),
                    onAll = { selection.toggleAll(items) }.takeIf { selection.keys.size < items.size },
                    onClose = selection::clear,
                )
            } else {
                BackButton(onBack)
            }
            DateHandle(mosaic.list, dates, bottomSpace = 84.dp + bottomInset)
            SelectionActions(selection, items, onTrashed = viewModel::refresh)
        },
    ) {
        if (album == null) return@GlassScreen
        val title = @Composable {
            AlbumTitle(
                title = album.name,
                hidden = selection.isActive,
                onCleanUp = onCleanUp.takeIf { items.isNotEmpty() },
                summary = when {
                    items.isEmpty() -> ""
                    album.isRecent -> "Last ${MediaGrouper.RECENT_DAYS} days, ${Labels.summary(items)}"
                    else -> Labels.summary(items)
                },
            )
        }
        if (items.isEmpty()) {
            title()
            EmptyState(
                text = "Nothing here yet",
                icon = loupeIcon(
                    if (album.isFavorites) R.drawable.ic_heart else R.drawable.ic_image,
                ),
            )
        } else {
            PhotoMosaic(
                mosaic = mosaic,
                rows = rows,
                items = items,
                selection = selection,
                bottomSpace = 40.dp + bottomInset,
                onOpen = onOpenItem,
                onPhotoSize = onPhotoSize,
                title = title,
            )
        }
    }
}
