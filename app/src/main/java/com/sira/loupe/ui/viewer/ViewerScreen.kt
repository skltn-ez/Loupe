package com.sira.loupe.ui.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.sira.loupe.LoupeApp
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.ViewerItems
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.PillBackButton
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.theme.Accent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable

private const val DOUBLE_TAP_ZOOM = 2.5f
private const val MAX_ZOOM = 6f
private const val ZOOM_EPSILON = 0.001f
private val ControlPillColor = Color(0xBF282828)

@Composable
fun ViewerScreen(
    source: String,
    startIndex: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = (context.applicationContext as LoupeApp).repository
    val viewModel: ViewerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ViewerViewModel(context.applicationContext, repository, source)
            }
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
                Text("Nothing to show", color = Color.White.copy(alpha = 0.6f))
            }
            else -> ViewerPager(
                items = state.items,
                startIndex = startIndex,
                onBack = onBack,
                player = viewModel.player,
                onPageChanged = { lastViewedIndex = it },
            )
        }
    }
}

@Composable
private fun ViewerPager(
    items: List<MediaItem>,
    startIndex: Int,
    onBack: () -> Unit,
    player: Player,
    onPageChanged: (Int) -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = ViewerItems.clampIndex(startIndex, items.size),
    ) { items.size }
    val scope = rememberCoroutineScope()
    val zoomStates = remember { mutableStateMapOf<Int, ZoomableState>() }
    var controlsVisible by remember { mutableStateOf(true) }

    val view = LocalView.current
    val activity = remember { view.context.findActivity() }
    DisposableEffect(controlsVisible, activity) {
        val controller = activity?.let {
            WindowCompat.getInsetsController(it.window, view)
        }
        if (controlsVisible) {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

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

    val surfaceController = remember { VideoSurfaceController(player) }

    // Load + autoplay the settled page's video; pause on photos and swipes.
    LaunchedEffect(pagerState.settledPage, items.size) {
        val item = items.getOrNull(pagerState.settledPage)
        if (item?.isVideo == true) {
            player.setMediaItem(
                ExoMediaItem.Builder().setUri(item.contentUri).build(),
            )
            player.prepare()
            player.play()
        } else {
            player.pause()
        }
    }
    LaunchedEffect(pagerState.isScrollInProgress) {
        if (pagerState.isScrollInProgress) player.pause()
    }

    // Pause in background, resume where it left off on return.
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeOnStart by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    resumeOnStart = player.isPlaying
                    if (player.isPlaying) player.pause()
                }
                Lifecycle.Event.ON_START -> {
                    if (resumeOnStart) {
                        resumeOnStart = false
                        if (items.getOrNull(pagerState.settledPage)?.isVideo == true) {
                            player.play()
                        }
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = currentZoom <= ZOOM_EPSILON,
            beyondViewportPageCount = 1,
            key = { items[it].id },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items[page]
            val onSingleTap = { controlsVisible = !controlsVisible }
            if (item.isVideo) {
                VideoPage(
                    item = item,
                    page = page,
                    isActive = page == pagerState.settledPage,
                    player = player,
                    zoomStates = zoomStates,
                    surfaceController = surfaceController,
                    onSingleTap = onSingleTap,
                )
            } else {
                PhotoPage(
                    item = item,
                    page = page,
                    zoomStates = zoomStates,
                    onSingleTap = onSingleTap,
                )
            }
        }

        val zoomBadgeText = run {
            val transform = zoomStates[pagerState.currentPage]?.contentTransformation
            val scale = if (transform == null || transform.isUnspecified) {
                1f
            } else {
                transform.scale.scaleX
            }
            if (items.getOrNull(pagerState.currentPage)?.isVideo == true) {
                Labels.zoomBadge(scale)
            } else {
                null
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                PillBackButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart),
                    size = 44.dp,
                    containerColor = ControlPillColor,
                )
                if (zoomBadgeText != null) {
                    ZoomBadge(
                        text = zoomBadgeText,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    PillLabel(
                        text = Labels.counter(pagerState.currentPage + 1, items.size),
                        modifier = Modifier.align(Alignment.Center),
                        backgroundColor = ControlPillColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Accent)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Color(0xFF0E0E0E),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun PhotoPage(
    item: MediaItem,
    page: Int,
    zoomStates: MutableMap<Int, ZoomableState>,
    onSingleTap: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val zoomableState = rememberZoomableState(
        zoomSpec = ZoomSpec(maxZoomFactor = MAX_ZOOM),
    )
    val imageState = rememberZoomableImageState(zoomableState)

    SideEffect {
        zoomStates[page] = zoomableState
    }

    ZoomableAsyncImage(
        model = item.contentUri,
        state = imageState,
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        onClick = { onSingleTap() },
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
private fun VideoPage(
    item: MediaItem,
    page: Int,
    isActive: Boolean,
    player: Player,
    zoomStates: MutableMap<Int, ZoomableState>,
    surfaceController: VideoSurfaceController,
    onSingleTap: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val zoomableState = rememberZoomableState(
        zoomSpec = ZoomSpec(maxZoomFactor = MAX_ZOOM),
    )
    SideEffect {
        zoomStates[page] = zoomableState
    }

    // Feed telephoto the video's display size so FIT pan/zoom bounds match
    // what the player actually shows (post-rotation).
    LaunchedEffect(player, isActive, item.contentUri) {
        if (!isActive) return@LaunchedEffect
        var attempts = 0
        while (attempts++ < 100) {
            val uri = player.currentMediaItem?.localConfiguration?.uri?.toString()
            if (player.playbackState == Player.STATE_READY && uri == item.contentUri) {
                val vs = player.videoSize
                if (vs.width > 0 && vs.height > 0) {
                    var w = vs.width
                    var h = vs.height
                    if (vs.unappliedRotationDegrees == 90 ||
                        vs.unappliedRotationDegrees == 270
                    ) {
                        val t = w
                        w = h
                        h = t
                    }
                    zoomableState.setContentLocation(
                        ZoomableContentLocation.scaledInsideAndCenterAligned(
                            Size(w.toFloat(), h.toFloat()),
                        ),
                    )
                    break
                }
            }
            delay(100)
        }
    }

    // First frame stays as poster; the active page gets a real TextureView player.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .zoomable(
                state = zoomableState,
                onClick = { onSingleTap() },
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
            ),
    ) {
        AsyncImage(
            model = item.contentUri,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        if (isActive) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val aspect = videoAspect(item)
                var w = maxWidth
                var h = w / aspect
                if (h > maxHeight) {
                    h = maxHeight
                    w = h * aspect
                }
                AndroidView(
                    factory = { context ->
                        TextureView(context).also { surfaceController.attach(it) }
                    },
                    onRelease = { surfaceController.detach(it) },
                    modifier = Modifier
                        .size(w, h)
                        .align(Alignment.Center),
                )
            }
        }
    }
}

private fun videoAspect(item: MediaItem): Float =
    if (item.width > 0 && item.height > 0) {
        item.width.toFloat() / item.height
    } else {
        16f / 9f
    }
