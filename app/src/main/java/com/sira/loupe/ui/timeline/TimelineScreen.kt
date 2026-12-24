package com.sira.loupe.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineEntry
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.MediaCell
import com.sira.loupe.ui.components.NavScrollFeed
import com.sira.loupe.ui.components.PillCount
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.GridBackground
import com.sira.loupe.ui.viewer.ReturnToViewedItem
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun TimelineScreen(
    viewModel: TimelineViewModel,
    title: String,
    showVideoCount: Boolean,
    onOpenItem: (MediaItem) -> Unit,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GridBackground)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = Accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.weight(1f))
            if (showVideoCount && !state.isLoading) {
                PillCount(
                    text = Labels.videos(state.items.size),
                    icon = Icons.Outlined.Videocam,
                )
            }
        }
        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
            state.entries.isEmpty() -> EmptyState(
                text = if (showVideoCount) "No videos yet" else "No media yet",
                icon = if (showVideoCount) Icons.Outlined.Videocam else Icons.Outlined.Image,
            )
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(
                    start = 2.dp,
                    top = 2.dp,
                    end = 2.dp,
                    bottom = 92.dp + bottomInset,
                ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = gridModifier,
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
                        is TimelineEntry.Header -> Text(
                            text = entry.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        )
                        is TimelineEntry.Media -> MediaCell(
                            item = entry.item,
                            onClick = { onOpenItem(entry.item) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}
