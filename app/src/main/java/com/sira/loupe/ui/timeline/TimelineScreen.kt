package com.sira.loupe.ui.timeline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineEntry
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.FrostedScreen
import com.sira.loupe.ui.components.MediaCell
import com.sira.loupe.ui.components.NavScrollFeed
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.ScreenHeader
import com.sira.loupe.ui.components.headerClearance
import com.sira.loupe.ui.grid.DateHandle
import com.sira.loupe.ui.grid.DateScroll
import com.sira.loupe.ui.grid.pinchToResize
import com.sira.loupe.ui.selection.SelectionActions
import com.sira.loupe.ui.selection.dragToSelect
import com.sira.loupe.ui.selection.rememberSelection
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.viewer.ReturnToViewedItem

@Composable
fun TimelineScreen(
    viewModel: TimelineViewModel,
    title: String,
    videosOnly: Boolean,
    onOpenItem: (MediaItem, GrowOrigin) -> Unit,
    onOpenSettings: (backdropUri: String?) -> Unit,
    onPhotosPerRow: (Int) -> Unit,
    returnKey: String,
    navFeed: NavScrollFeed? = null,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val gridState = rememberLazyGridState()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val nearTopPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        24.dp.toPx()
    }
    val scrollConnection = remember(navFeed) {
        navFeed?.connection {
            gridState.firstVisibleItemIndex == 0 &&
                gridState.firstVisibleItemScrollOffset < nearTopPx
        }
    }
    val gridModifier = Modifier
        .fillMaxSize()
        .let { if (scrollConnection != null) it.nestedScroll(scrollConnection) else it }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    ReturnToViewedItem(returnKey, gridState, state.entries) { key ->
        state.entries.indexOfFirst {
            it is TimelineEntry.Media && Favorites.keyFor(it.item) == key
        }
    }

    val dates = remember(state.entries) { DateScroll.timelineDates(state.entries) }
    val selection = rememberSelection(state.items)
    if (navFeed != null) {
        DisposableEffect(navFeed, selection.isActive) {
            navFeed.hidden = selection.isActive
            onDispose { navFeed.hidden = false }
        }
    }

    val backdropUri = state.items.firstOrNull()?.contentUri
    FrostedScreen(
        backdropUri = backdropUri,
        modifier = modifier,
        overlay = {
            if (selection.isActive) {
                ScreenHeader(
                    title = Labels.selected(selection.keys.size),
                    onClose = selection::clear,
                )
            } else ScreenHeader(
                title = title,
                count = when {
                    state.isLoading -> null
                    videosOnly -> Labels.videos(state.items.size)
                    else -> Labels.items(state.items.size)
                },
                countIcon = if (videosOnly) Icons.Outlined.Videocam else Icons.Outlined.Image,
                onOpenSettings = { onOpenSettings(backdropUri) },
            )
            DateHandle(gridState, dates, bottomSpace = 92.dp + bottomInset)
            SelectionActions(selection, state.items, onTrashed = viewModel::refresh)
        },
    ) {
        when {
            state.isLoading -> CircularProgressIndicator(
                color = Accent,
                modifier = Modifier.align(Alignment.Center),
            )
            state.entries.isEmpty() -> EmptyState(
                text = if (videosOnly) "No videos yet" else "No media yet",
                icon = if (videosOnly) Icons.Outlined.Videocam else Icons.Outlined.Image,
            )
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(LocalSettings.current.photosPerRow),
                contentPadding = PaddingValues(
                    start = 2.dp,
                    top = headerClearance(),
                    end = 2.dp,
                    bottom = 92.dp + bottomInset,
                ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = gridModifier
                    .pinchToResize(gridState, onPhotosPerRow)
                    .dragToSelect(gridState, selection) { position ->
                        (state.entries.getOrNull(position) as? TimelineEntry.Media)
                            ?.let { Favorites.keyFor(it.item) }
                    },
            ) {
                items(
                    items = state.entries,
                    key = { it.key },
                    span = { entry ->
                        if (entry is TimelineEntry.Header) {
                            GridItemSpan(maxLineSpan)
                        } else {
                            GridItemSpan(1)
                        }
                    },
                ) { entry ->
                    when (entry) {
                        is TimelineEntry.Header -> Box(
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            PillLabel(
                                text = entry.label,
                                icon = Icons.Outlined.CalendarToday,
                                iconSize = 13.dp,
                                iconSpacing = 6.dp,
                                height = 32.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            )
                        }
                        is TimelineEntry.Media -> MediaCell(
                            item = entry.item,
                            onOpen = { from -> onOpenItem(entry.item, from) },
                            onSelect = { selection.toggle(entry.item) },
                            selected = selection.selectedOrNull(entry.item),
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}
