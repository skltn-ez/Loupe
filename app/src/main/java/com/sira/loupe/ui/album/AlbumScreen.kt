package com.sira.loupe.ui.album

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.MediaCell
import com.sira.loupe.ui.components.PillBackButton
import com.sira.loupe.ui.components.PillCount
import com.sira.loupe.ui.theme.GridBackground
import com.sira.loupe.ui.theme.PillSurface
import com.sira.loupe.ui.viewer.ReturnToViewedItem
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun AlbumScreen(
    viewModel: AlbumViewModel,
    onBack: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GridBackground)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillBackButton(
                onClick = onBack,
                size = 44.dp,
                containerColor = PillSurface,
            )
            Text(
                text = album?.name ?: "",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            )
            if (album != null) {
                PillCount(
                    text = Labels.items(album.items.size),
                    icon = if (album.isFavorites) {
                        Icons.Filled.Favorite
                    } else {
                        Icons.Outlined.PhotoLibrary
                    },
                )
            }
        }
        if (album != null && album.items.isEmpty()) {
            EmptyState(
                text = "Nothing here yet",
                icon = if (album.isFavorites) {
                    Icons.Filled.Favorite
                } else {
                    Icons.Outlined.PhotoLibrary
                },
            )
        } else if (album != null) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                items(album.items, key = { it.id }) { item ->
                    MediaCell(
                        item = item,
                        onClick = { onOpenItem(item) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}
