package com.sira.loupe.ui.album

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.FrostedScreen
import com.sira.loupe.ui.components.MediaCell
import com.sira.loupe.ui.components.ScreenHeader
import com.sira.loupe.ui.components.headerClearance
import com.sira.loupe.ui.grid.DateHandle
import com.sira.loupe.ui.grid.DateScroll
import com.sira.loupe.ui.grid.pinchToResize
import com.sira.loupe.ui.selection.SelectionActions
import com.sira.loupe.ui.selection.dragToSelect
import com.sira.loupe.ui.selection.rememberSelection
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.viewer.ReturnToViewedItem

@Composable
fun AlbumScreen(
    viewModel: AlbumViewModel,
    onBack: () -> Unit,
    onOpenItem: (MediaItem, GrowOrigin) -> Unit,
    onPhotosPerRow: (Int) -> Unit,
    returnKey: String,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val album = state.album
    val lifecycleOwner = LocalLifecycleOwner.current
    val gridState = rememberLazyGridState()
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    ReturnToViewedItem(returnKey, gridState, album) { key ->
        album?.items.orEmpty().indexOfFirst { Favorites.keyFor(it) == key }
    }

    // The album disappears once its last item is trashed or moved.
    LaunchedEffect(state.notFound) {
        if (state.notFound) onBack()
    }

    val items = album?.items.orEmpty()
    val dates = remember(items) { DateScroll.itemDates(items) }
    val selection = rememberSelection(items)

    val albumIcon = if (album?.isFavorites == true) {
        Icons.Filled.Favorite
    } else {
        Icons.Outlined.PhotoLibrary
    }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    FrostedScreen(
        backdropUri = album?.cover?.contentUri,
        modifier = modifier,
        overlay = {
            if (selection.isActive) {
                ScreenHeader(
                    title = Labels.selected(selection.keys.size),
                    onClose = selection::clear,
                )
            } else ScreenHeader(
                title = album?.name.orEmpty(),
                count = album?.let { Labels.items(it.items.size) },
                countIcon = albumIcon,
                onBack = onBack,
            )
            DateHandle(gridState, dates, bottomSpace = 84.dp + bottomInset)
            SelectionActions(selection, items, onTrashed = viewModel::refresh)
        },
    ) {
        if (album != null && album.items.isEmpty()) {
            EmptyState(
                text = "Nothing here yet",
                icon = albumIcon,
            )
        } else if (album != null) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(LocalSettings.current.photosPerRow),
                contentPadding = PaddingValues(
                    start = 2.dp,
                    top = headerClearance(),
                    end = 2.dp,
                    bottom = 2.dp + bottomInset,
                ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .pinchToResize(gridState, onPhotosPerRow)
                    .dragToSelect(gridState, selection) { position ->
                        items.getOrNull(position)?.let(Favorites::keyFor)
                    },
            ) {
                items(items, key = Favorites::keyFor) { item ->
                    MediaCell(
                        item = item,
                        onOpen = { from -> onOpenItem(item, from) },
                        onSelect = { selection.toggle(item) },
                        selected = selection.selectedOrNull(item),
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}
