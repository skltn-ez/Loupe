package com.sira.loupe.ui.albums

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sira.loupe.R
import com.sira.loupe.data.Album
import com.sira.loupe.data.AlbumMerge
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.CellBounds
import com.sira.loupe.ui.components.FrostState
import com.sira.loupe.ui.components.GlassScreen
import com.sira.loupe.ui.components.NavScrollFeed
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.ReportPage
import com.sira.loupe.ui.components.SelectionHeader
import com.sira.loupe.ui.components.SelectionMark
import com.sira.loupe.ui.components.TabTitle
import com.sira.loupe.ui.components.Thumbnail
import com.sira.loupe.ui.components.TileShape
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.photoEdge
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.components.selectedScale
import com.sira.loupe.ui.components.topEdgeFade
import com.sira.loupe.ui.grid.MosaicLayout
import com.sira.loupe.ui.rememberWriteRequest
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlbumsScreen(
    viewModel: AlbumsViewModel,
    onOpenAlbum: (Long, GrowOrigin) -> Unit,
    onOpenSettings: () -> Unit,
    navFeed: NavScrollFeed,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val bottomInset = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val gridState = rememberLazyGridState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }
    val frost = remember { FrostState() }
    navFeed.ReportPage(
        frost = frost,
        scrolled = { gridState.scrolledFromTop() },
        isScrolling = { gridState.isScrollInProgress },
        scrollToTop = { gridState.animateScrollToItem(0) },
    )

    // In tab order, so the sheet lists them the same way.
    val picked = state.albums.filter { it.id in state.picked }
    val picking = picked.isNotEmpty()
    var mergeOpen by remember { mutableStateOf(false) }
    var chosenId by remember { mutableStateOf<Long?>(null) }
    var mergeTarget by remember { mutableStateOf<Album?>(null) }
    val askWrite = rememberWriteRequest { items ->
        mergeTarget?.let { viewModel.merge(items, it) }
    }
    BackHandler(enabled = picking) { viewModel.endPicking() }
    DisposableEffect(navFeed, picking) {
        navFeed.hidden = picking
        onDispose { navFeed.hidden = false }
    }

    GlassScreen(
        modifier = modifier,
        frost = frost,
        overlay = {
            if (picking) {
                SelectionHeader(Labels.selected(picked.size)) { viewModel.endPicking() }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 20.dp),
                ) {
                    when {
                        state.merging -> PillLabel(text = "Merging…", height = 52.dp)
                        picked.size < 2 -> PillLabel(text = "Pick another album", height = 52.dp)
                        else -> PillButton(
                            text = "Merge",
                            onClick = {
                                chosenId = AlbumMerge.firstChoice(picked)?.id
                                mergeOpen = true
                            },
                            height = 52.dp,
                        )
                    }
                }
            }
            MergeSheet(
                visible = mergeOpen && picked.size >= 2,
                picked = picked,
                chosenId = chosenId,
                onChoose = { chosenId = it },
                onMerge = { target ->
                    mergeOpen = false
                    mergeTarget = target
                    askWrite(AlbumMerge.movedItems(picked, target))
                },
                onDismiss = { mergeOpen = false },
            )
        },
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(bottom = 104.dp + bottomInset),
            horizontalArrangement = Arrangement.spacedBy(MosaicLayout.GAP.dp),
            verticalArrangement = Arrangement.spacedBy(MosaicLayout.GAP.dp),
            modifier = Modifier
                .fillMaxSize()
                .topEdgeFade { gridState.scrolledFromTop() },
        ) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.padding(bottom = 10.dp)) {
                    TabTitle(
                        title = "Albums",
                        summary = if (state.isLoading) "" else Labels.albums(state.albums.size),
                        onOpenSettings = onOpenSettings,
                        hidden = picking,
                    )
                }
            }
            items(state.albums, key = { it.id }) { album ->
                AlbumCard(
                    album = album,
                    picking = picking,
                    picked = album.id in state.picked,
                    onOpen = { from -> onOpenAlbum(album.id, from) },
                    onPick = { viewModel.togglePick(album) },
                    modifier = Modifier.animateItem(),
                )
            }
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

/**
 * A square cover with the album's name and count inside it. A long press picks it; while
 * picking, a tap picks or unpicks it. Albums that can't be picked are dimmed then.
 */
@Composable
private fun AlbumCard(
    album: Album,
    picking: Boolean,
    picked: Boolean,
    onOpen: (GrowOrigin) -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cell = remember { CellBounds() }
    val pickable = AlbumMerge.canPick(album)
    // Only what can be picked shows a mark.
    val selected: Boolean? = if (picking && pickable) picked else null
    val longClick: (() -> Unit)? = if (pickable) ({ onPick() }) else null
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .alpha(if (picking && !pickable) 0.4f else 1f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPlaced { cell.coordinates = it }
                .pressScale(interactionSource, pressedScale = 0.96f)
                .then(selectedScale(selected))
                .clip(TileShape)
                .background(LocalSkin.current.card)
                .photoEdge()
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onLongClickLabel = if (pickable) "Select" else null,
                    onLongClick = longClick,
                    onClick = {
                        if (!picking) {
                            onOpen(cell.growOrigin())
                        } else if (pickable) {
                            onPick()
                        }
                    },
                )
                .semantics { if (selected != null) this.selected = selected },
            contentAlignment = Alignment.Center,
        ) {
            val cover = album.cover
            when {
                album.isRecent && album.items.size >= 4 -> FourCovers(album.items.take(4))
                cover != null -> Thumbnail(
                    uri = cover.contentUri,
                    contentDescription = null,
                    sharpen = !cover.isVideo,
                )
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
        if (selected != null) {
            SelectionMark(
                selected = selected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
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
        verticalArrangement = Arrangement.spacedBy(MosaicLayout.GAP.dp),
    ) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(MosaicLayout.GAP.dp),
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
