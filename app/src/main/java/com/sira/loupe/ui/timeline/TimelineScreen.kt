package com.sira.loupe.ui.timeline

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.sira.loupe.data.MediaItem
import com.sira.loupe.settings.PhotoSize
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.FrostState
import com.sira.loupe.ui.components.GlassScreen
import com.sira.loupe.ui.components.NavScrollFeed
import com.sira.loupe.ui.components.ReportPage
import com.sira.loupe.ui.components.SelectionHeader
import com.sira.loupe.ui.components.TabTitle
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.grid.DateHandle
import com.sira.loupe.ui.grid.DateScroll
import com.sira.loupe.ui.grid.MosaicLayout
import com.sira.loupe.ui.grid.PhotoMosaic
import com.sira.loupe.ui.grid.rememberMosaic
import com.sira.loupe.ui.grid.scrolledFromTop
import com.sira.loupe.ui.selection.SelectionActions
import com.sira.loupe.ui.selection.rememberSelection
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.viewer.ReturnToViewedItem

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    viewModel: TimelineViewModel,
    title: String,
    videosOnly: Boolean,
    onOpenItem: (MediaItem, GrowOrigin) -> Unit,
    onOpenSettings: () -> Unit,
    onPhotoSize: (PhotoSize) -> Unit,
    onCleanUp: () -> Unit,
    returnKey: String,
    navFeed: NavScrollFeed,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val bottomInset = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val (mosaic, rows) = rememberMosaic(state.entries, MosaicLayout::timeline)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    ReturnToViewedItem(returnKey, mosaic, rows) { key ->
        state.items.indexOfFirst { Favorites.keyFor(it) == key }
    }
    val frost = remember { FrostState() }
    navFeed.ReportPage(
        frost = frost,
        scrolled = { mosaic.list.scrolledFromTop() },
        isScrolling = { mosaic.list.isScrollInProgress },
        scrollToTop = { mosaic.list.animateScrollToItem(0) },
    )

    val dates = remember(rows) { DateScroll.rowDates(rows) }
    val selection = rememberSelection(state.items)
    DisposableEffect(navFeed, selection.isActive) {
        navFeed.hidden = selection.isActive
        onDispose { navFeed.hidden = false }
    }

    GlassScreen(
        modifier = modifier,
        frost = frost,
        overlay = {
            if (selection.isActive) {
                SelectionHeader(
                    text = Labels.selected(selection.keys.size),
                    onAll = { selection.toggleAll(state.items) }.takeIf { selection.keys.size < state.items.size },
                    onClose = selection::clear,
                )
            }
            // Its month label stays clear of the back-to-top button.
            DateHandle(mosaic.list, dates, bottomSpace = 134.dp + bottomInset)
            SelectionActions(selection, state.items, onTrashed = viewModel::refresh)
        },
    ) {
        val summary = when {
            state.isLoading -> ""
            videosOnly -> Labels.videos(state.items.size)
            else -> Labels.summary(state.items)
        }
        val tabTitle = @Composable {
            TabTitle(
                title = title,
                summary = summary,
                onOpenSettings = onOpenSettings,
                hidden = selection.isActive,
                onCleanUp = onCleanUp.takeIf { state.items.isNotEmpty() },
            )
        }
        when {
            state.isLoading -> tabTitle()
            state.entries.isEmpty() -> {
                tabTitle()
                EmptyState(
                    text = when {
                        LocalSettings.current.hiddenAlbums.isNotEmpty() ->
                            if (videosOnly) "No videos in your essential albums" else "Nothing in your essential albums"
                        videosOnly -> "No videos yet"
                        else -> "No photos or videos yet"
                    },
                    icon = loupeIcon(R.drawable.ic_image),
                )
            }
            else -> PhotoMosaic(
                mosaic = mosaic,
                rows = rows,
                items = state.items,
                selection = selection,
                bottomSpace = 104.dp + bottomInset,
                onOpen = onOpenItem,
                onPhotoSize = onPhotoSize,
                title = tabTitle,
            )
        }
    }
}
