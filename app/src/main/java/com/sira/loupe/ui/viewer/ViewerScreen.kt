package com.sira.loupe.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil3.compose.AsyncImage
import com.sira.loupe.LoupeApp
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.ViewerItems
import com.sira.loupe.ui.theme.Accent
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.ZoomSpec

private const val DOUBLE_TAP_ZOOM = 2.5f
private const val MAX_ZOOM = 6f
private const val ZOOM_EPSILON = 0.001f

@Composable
fun ViewerScreen(
    source: String,
    startIndex: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = (context.applicationContext as LoupeApp).repository
    val viewModel: ViewerViewModel = viewModel(
        factory = viewModelFactory {
            initializer { ViewerViewModel(repository, source) }
        },
    )
    val state by viewModel.state.collectAsState()

    var lastViewedIndex by remember { mutableIntStateOf(startIndex) }
    DisposableEffect(Unit) {
        onDispose {
            ViewerReturnBus.post(viewModel.source.encode(), lastViewedIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
            state.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Text(
                    "Nothing to show",
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
            else -> ViewerPager(
                items = state.items,
                startIndex = startIndex,
                onPageChanged = { lastViewedIndex = it },
            )
        }
    }
}

@Composable
private fun ViewerPager(
    items: List<MediaItem>,
    startIndex: Int,
    onPageChanged: (Int) -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = ViewerItems.clampIndex(startIndex, items.size),
    ) { items.size }
    val scope = rememberCoroutineScope()
    val zoomStates = remember { mutableStateMapOf<Int, ZoomableState>() }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { onPageChanged(it) }
    }

    // Swiping away resets the previous page's zoom to 1x.
    LaunchedEffect(pagerState.settledPage, items.size) {
        val settled = pagerState.settledPage
        zoomStates.forEach { (page, zoomState) ->
            if (page != settled) {
                scope.launch { zoomState.resetZoom() }
            }
        }
    }

    val currentZoom = zoomStates[pagerState.currentPage]?.zoomFraction ?: 0f

    HorizontalPager(
        state = pagerState,
        userScrollEnabled = currentZoom <= ZOOM_EPSILON,
        beyondViewportPageCount = 1,
        key = { items[it].id },
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        val item = items[page]
        if (item.isVideo) {
            VideoPage(item = item)
        } else {
            PhotoPage(
                item = item,
                page = page,
                zoomStates = zoomStates,
            )
        }
    }
}

@Composable
private fun PhotoPage(
    item: MediaItem,
    page: Int,
    zoomStates: MutableMap<Int, ZoomableState>,
) {
    val scope = rememberCoroutineScope()
    val zoomableState = rememberZoomableState(
        zoomSpec = ZoomSpec(maxZoomFactor = MAX_ZOOM),
    )
    val imageState = rememberZoomableImageState(zoomableState)

    androidx.compose.runtime.SideEffect {
        zoomStates[page] = zoomableState
    }

    ZoomableAsyncImage(
        model = item.contentUri,
        state = imageState,
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        onDoubleClick = { state, centroid ->
            scope.launch {
                val zoomed = (state.zoomFraction ?: 0f) > ZOOM_EPSILON
                if (zoomed) {
                    state.resetZoom()
                } else {
                    state.zoomTo(DOUBLE_TAP_ZOOM, centroid)
                }
            }
        },
    )
}

@Composable
private fun VideoPage(item: MediaItem) {
    // Phase 3 placeholder: first frame, FIT, centered play affordance.
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = item.contentUri,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(72.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}
