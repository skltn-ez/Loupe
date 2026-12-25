package com.sira.loupe.ui.albums

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sira.loupe.data.Album
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.CellBounds
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.FrostedScreen
import com.sira.loupe.ui.components.NavScrollFeed
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.ScreenHeader
import com.sira.loupe.ui.components.Thumbnail
import com.sira.loupe.ui.components.headerClearance
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.GlassLabel
import com.sira.loupe.ui.theme.GrowOrigin

@Composable
fun AlbumsScreen(
    viewModel: AlbumsViewModel,
    onOpenAlbum: (Long, GrowOrigin) -> Unit,
    onOpenSettings: (backdropUri: String?) -> Unit,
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
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val backdropUri = state.albums.firstNotNullOfOrNull { it.cover }?.contentUri
    FrostedScreen(
        backdropUri = backdropUri,
        modifier = modifier,
        overlay = {
            ScreenHeader(
                title = "Albums",
                count = if (state.isLoading) {
                    null
                } else {
                    Labels.albums(state.albums.count { !it.isFavorites })
                },
                countIcon = Icons.Outlined.PhotoAlbum,
                onOpenSettings = { onOpenSettings(backdropUri) },
            )
        },
    ) {
        when {
            state.isLoading -> CircularProgressIndicator(
                color = Accent,
                modifier = Modifier.align(Alignment.Center),
            )
            state.albums.isEmpty() -> EmptyState(
                text = "No media found",
                icon = Icons.Outlined.PhotoAlbum,
            )
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = headerClearance() + 4.dp,
                    end = 12.dp,
                    bottom = 92.dp + bottomInset,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = gridModifier,
            ) {
                items(state.albums, key = { it.id }) { album ->
                    AlbumCard(
                        album = album,
                        onOpen = { from -> onOpenAlbum(album.id, from) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumCard(
    album: Album,
    onOpen: (GrowOrigin) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cell = remember { CellBounds() }
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .onPlaced { cell.coordinates = it }
                .pressScale(interactionSource, pressedScale = 0.96f)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = { onOpen(cell.growOrigin()) },
                ),
            contentAlignment = Alignment.Center,
        ) {
            val cover = album.cover
            if (cover != null) {
                Thumbnail(uri = cover.contentUri, contentDescription = album.name)
            } else if (album.isFavorites) {
                Icon(
                    imageVector = Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = Accent,
                    modifier = Modifier.size(40.dp),
                )
            }
            PillLabel(
                text = Labels.count(album.count),
                icon = if (album.isFavorites) {
                    Icons.Filled.Favorite
                } else {
                    Icons.Outlined.PhotoLibrary
                },
                containerColor = GlassLabel,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .semantics { contentDescription = Labels.items(album.count) },
            )
        }
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
