package com.sira.loupe.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import com.sira.loupe.LoupeApp
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.ViewerItems
import com.sira.loupe.ui.theme.Accent
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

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
                ViewerPlaceholderText("Nothing to show")
            }
            else -> {
                val pagerState = rememberPagerState(
                    initialPage = ViewerItems.clampIndex(startIndex, state.items.size),
                ) { state.items.size }

                androidx.compose.runtime.LaunchedEffect(pagerState, state.items.size) {
                    androidx.compose.runtime.snapshotFlow { pagerState.currentPage }
                        .collect { lastViewedIndex = it }
                }

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    key = { state.items[it].id },
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    ViewerPage(item = state.items[page])
                }
            }
        }
    }
}

@Composable
private fun ViewerPage(item: MediaItem) {
    // Phase 2 placeholder page; Task 2 adds zoom for photos, Task 3 video frame.
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = item.contentUri,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ViewerPlaceholderText(text: String) {
    androidx.compose.material3.Text(text, color = Color.White.copy(alpha = 0.6f))
}
