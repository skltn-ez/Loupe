package com.sira.loupe.ui.albums

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sira.loupe.R
import com.sira.loupe.data.Album
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.CellBounds
import com.sira.loupe.ui.components.FrostState
import com.sira.loupe.ui.components.NavScrollFeed
import com.sira.loupe.ui.components.ReportPage
import com.sira.loupe.ui.components.TabTitle
import com.sira.loupe.ui.components.Thumbnail
import com.sira.loupe.ui.components.TileShape
import com.sira.loupe.ui.components.frostSource
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.photoEdge
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.components.topEdgeFade
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType

@Composable
fun AlbumsScreen(
    viewModel: AlbumsViewModel,
    onOpenAlbum: (Long, GrowOrigin) -> Unit,
    onOpenSettings: () -> Unit,
    navFeed: NavScrollFeed,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val gridState = rememberLazyGridState()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val nearTopPx = with(LocalDensity.current) { 24.dp.toPx() }
    val scrollConnection = remember(navFeed, gridState) {
        navFeed.connection { gridState.scrolledFromTop() < nearTopPx }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    val frost = remember { FrostState() }
    navFeed.ReportPage(
        frost = frost,
        scrolled = { gridState.scrolledFromTop() },
        scrollToTop = { gridState.animateScrollToItem(0) },
    )

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(150.dp),
        contentPadding = PaddingValues(bottom = 104.dp + bottomInset),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxSize()
            .frostSource(frost)
            .background(LocalSkin.current.background)
            .nestedScroll(scrollConnection)
            .topEdgeFade { gridState.scrolledFromTop() },
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.padding(bottom = 10.dp)) {
                TabTitle(
                    title = "Albums",
                    summary = if (state.isLoading) "" else Labels.albums(state.albums.size),
                    onOpenSettings = onOpenSettings,
                )
            }
        }
        items(state.albums, key = { it.id }) { album ->
            AlbumCard(
                album = album,
                onOpen = { from -> onOpenAlbum(album.id, from) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

private fun LazyGridState.scrolledFromTop(): Float =
    if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else Float.POSITIVE_INFINITY

// Dark enough for white text on any photo.
private val NameFade = Brush.verticalGradient(
    0f to Color.Transparent,
    0.55f to Color.Black.copy(alpha = 0.5f),
    1f to Color.Black.copy(alpha = 0.72f),
)

/** A square cover with the album's name and count inside it. */
@Composable
private fun AlbumCard(
    album: Album,
    onOpen: (GrowOrigin) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cell = remember { CellBounds() }
    Box(
        modifier = modifier
            .onPlaced { cell.coordinates = it }
            .pressScale(interactionSource, pressedScale = 0.96f)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(TileShape)
            .background(LocalSkin.current.card)
            .photoEdge()
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = { onOpen(cell.growOrigin()) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val cover = album.cover
        when {
            album.isRecent && album.items.size >= 4 -> FourCovers(album.items.take(4))
            cover != null -> Thumbnail(uri = cover.contentUri, contentDescription = null)
            else -> Icon(
                imageVector = loupeIcon(R.drawable.ic_heart),
                contentDescription = null,
                tint = LocalSkin.current.quiet,
                modifier = Modifier.size(40.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(NameFade)
                .padding(start = 16.dp, top = 44.dp, end = 12.dp, bottom = 11.dp),
        ) {
            Text(
                text = album.name,
                style = LoupeType.row.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = Labels.count(album.count),
                style = LoupeType.count,
                color = Color.White,
                modifier = Modifier.semantics { contentDescription = Labels.items(album.count) },
            )
        }
    }
}

@Composable
private fun FourCovers(items: List<MediaItem>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalSkin.current.background),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                pair.forEach { item ->
                    Box(Modifier.weight(1f).photoEdge(corner = 0.dp)) {
                        Thumbnail(uri = item.contentUri, contentDescription = null)
                    }
                }
            }
        }
    }
}
