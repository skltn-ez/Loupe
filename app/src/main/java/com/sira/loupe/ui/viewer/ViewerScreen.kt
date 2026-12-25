package com.sira.loupe.ui.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil3.compose.AsyncImage
import com.sira.loupe.LoupeApp
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.ViewerItems
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.shareMedia
import com.sira.loupe.ui.components.FrostedScreen
import com.sira.loupe.ui.components.PillBackButton
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.player.MiniVideo
import com.sira.loupe.ui.player.PlaybackMath
import com.sira.loupe.ui.player.PlaybackViewModel
import com.sira.loupe.ui.player.detectVideoGestures
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.GridBackground
import com.sira.loupe.ui.theme.LocalGrowOrigins
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.theme.OnAccent
import com.sira.loupe.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable

private const val MAX_ZOOM = 6f
private const val ZOOM_EPSILON = 0.001f

@Composable
fun ViewerScreen(
    source: String,
    startKey: Long,
    playback: PlaybackViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    opened: MediaItem? = null,
) {
    val context = LocalContext.current
    val growOrigins = LocalGrowOrigins.current
    val repository = (context.applicationContext as LoupeApp).repository
    val viewModel: ViewerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ViewerViewModel(repository, source, opened, playback::onViewerClosed)
            }
        },
    )
    val state by viewModel.state.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GridBackground),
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
                startKey = startKey,
                onBack = onBack,
                playback = playback,
                onOpenVideo = { item -> playback.openInViewer(item, viewModel) },
                // An opened file has no other screen for a miniplayer to float over.
                onMinimize = if (opened != null) {
                    null
                } else {
                    { item ->
                        // Ignore repeat taps while this screen fades out.
                        if (playback.mini == null) {
                            playback.minimize(MiniVideo(item, source))
                            onBack()
                        }
                    }
                },
                onItemViewed = { item ->
                    ViewerReturnBus.post(source, item)
                    growOrigins.onViewed(Favorites.keyFor(item))
                },
                isFavorite = { item -> Favorites.keyFor(item) in favoriteIds },
                onShare = { item -> shareMedia(context, listOf(item)) },
                onFavorite = viewModel::onToggleFavorite,
                onTrashConfirmed = viewModel::removeItem,
            )
        }
    }
}

@Composable
private fun ViewerPager(
    items: List<MediaItem>,
    startKey: Long,
    onBack: () -> Unit,
    playback: PlaybackViewModel,
    onOpenVideo: (MediaItem) -> Unit,
    onMinimize: ((MediaItem) -> Unit)?,
    onItemViewed: (MediaItem) -> Unit,
    isFavorite: (MediaItem) -> Boolean,
    onShare: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit,
    onTrashConfirmed: (MediaItem) -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = ViewerItems.startPage(items, startKey),
    ) { items.size }
    val scope = rememberCoroutineScope()
    val zoomStates = remember { mutableStateMapOf<Int, ZoomableState>() }
    var controlsVisible by rememberSaveable { mutableStateOf(true) }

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

    // Restarts with the list so a trash that keeps the page index still counts.
    LaunchedEffect(pagerState, items) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            items.getOrNull(page)?.let(onItemViewed)
        }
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

    // Derived, so a pinch redraws the photo without rebuilding the whole screen.
    val zoomed by remember {
        derivedStateOf {
            (zoomStates[pagerState.currentPage]?.zoomFraction ?: 0f) > ZOOM_EPSILON
        }
    }

    // ---- trash: system confirmation, then remove from pager ----
    val context = LocalContext.current
    var pendingTrash by remember { mutableStateOf<Pair<MediaItem, Int>?>(null) }
    var pendingRemoval by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val trashLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val pending = pendingTrash
        pendingTrash = null
        if (result.resultCode == Activity.RESULT_OK && pending != null) {
            val (item, index) = pending
            pendingRemoval = index to items.size
            onTrashConfirmed(item)
        }
    }

    fun requestTrash(item: MediaItem) {
        val pendingIntent = MediaStore.createTrashRequest(
            context.contentResolver,
            listOf(Uri.parse(item.contentUri)),
            /* value = */ true,
        )
        pendingTrash = item to pagerState.settledPage
        trashLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
    }

    // After the VM drops the item, keep the pager on the next item
    // (previous if it was last) or leave when the list is empty.
    LaunchedEffect(items.size) {
        val removal = pendingRemoval ?: return@LaunchedEffect
        if (items.size == removal.second - 1) {
            pendingRemoval = null
            val target = ViewerItems.indexAfterRemoval(removal.first, items.size)
            if (target == null) {
                onBack()
            } else {
                pagerState.animateScrollToPage(target)
            }
        }
    }

    val settings = LocalSettings.current
    val player = playback.player

    // Load + autoplay the settled page's video; pause on photos and swipes.
    // A video in the miniplayer plays on until another one is opened.
    LaunchedEffect(pagerState.settledPage, items.size) {
        val item = items.getOrNull(pagerState.settledPage)
        if (item?.isVideo == true) {
            onOpenVideo(item)
        } else if (playback.mini == null) {
            player.pause()
        }
    }
    var pausedBySwipe by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pagerState.isScrollInProgress) {
        if (playback.mini != null) return@LaunchedEffect
        if (pagerState.isScrollInProgress) {
            pausedBySwipe = items.getOrNull(pagerState.settledPage)
                ?.takeIf { player.playWhenReady && playback.isLoaded(it) }?.contentUri
            player.pause()
        } else if (pausedBySwipe != null) {
            // Swiped back to the same video: carry on. New pages autoplay above.
            val settled = items.getOrNull(pagerState.settledPage)
            if (settled?.contentUri == pausedBySwipe) player.play()
            pausedBySwipe = null
        }
    }

    // ---- playback state polling (scrubber + play/pause icon) ----
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    val isPlaying = playback.isPlaying && playback.mini == null
    var isScrubbing by remember { mutableStateOf(false) }
    var rotationMode by rememberSaveable { mutableStateOf(settings.rotation) }
    val autoHide = remember { ControlsAutoHide() }

    LaunchedEffect(Unit) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }

    // Auto-hide controls 3 s after the last interaction while playing.
    LaunchedEffect(controlsVisible, isPlaying, isScrubbing) {
        while (controlsVisible) {
            delay(200)
            if (autoHide.shouldHide(
                    SystemClock.elapsedRealtime(), isPlaying, isScrubbing)
            ) {
                controlsVisible = false
            }
        }
    }

    fun interactWithControls() {
        autoHide.onInteraction(SystemClock.elapsedRealtime())
        controlsVisible = true
    }

    // ---- rotation lock ----
    LaunchedEffect(rotationMode) {
        activity?.requestedOrientation = when (rotationMode) {
            ViewerRotation.Auto -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ViewerRotation.Portrait -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            ViewerRotation.Landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
    DisposableEffect(activity) {
        onDispose {
            if (activity?.isChangingConfigurations != true) {
                activity?.requestedOrientation =
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    FrostedScreen(
        backdropUri = items.getOrNull(pagerState.currentPage)?.contentUri,
        overlay = {
            val isCurrentVideo =
                items.getOrNull(pagerState.currentPage)?.isVideo == true

            AnimatedVisibility(
                visible = controlsVisible && !playback.boosted,
                modifier = Modifier.fillMaxSize(),
                enter = Motion.fadeEnter,
                exit = Motion.fadeExit,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillBackButton(onClick = onBack)
                        Box(modifier = Modifier.weight(1f)) {
                            CounterPill(
                                // One item needs no count, only its zoom.
                                zoomState = zoomStates[pagerState.currentPage],
                                counter = Labels.counter(pagerState.currentPage + 1, items.size)
                                    .takeIf { items.size > 1 },
                            )
                        }
                        if (isCurrentVideo) {
                            PillIconButton(
                                icon = if (playback.muted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = if (playback.muted) "Unmute" else "Mute",
                                onClick = {
                                    interactWithControls()
                                    playback.toggleMute()
                                },
                            )
                        }
                        PillButton(
                            text = rotationMode.label,
                            icon = Icons.Filled.ScreenRotation,
                            onClick = {
                                interactWithControls()
                                rotationMode = rotationMode.next()
                            },
                            modifier = Modifier.semantics { contentDescription = "Rotation" },
                        )
                    }

                    if (isCurrentVideo) {
                        PlayControls(
                            isPlaying = isPlaying,
                            onTogglePlay = {
                                interactWithControls()
                                playback.togglePlay()
                            },
                            onSkip = { deltaMs ->
                                interactWithControls()
                                playback.skip(deltaMs)
                            },
                            modifier = Modifier.align(Alignment.Center),
                        )

                        ScrubberPill(
                            positionMs = positionMs,
                            durationMs = durationMs,
                            looping = settings.loop,
                            onScrubStart = {
                                isScrubbing = true
                                interactWithControls()
                            },
                            onScrub = { fraction ->
                                player.seekTo(
                                    (fraction * player.duration.coerceAtLeast(1L)).toLong(),
                                )
                            },
                            onScrubEnd = {
                                isScrubbing = false
                                interactWithControls()
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 12.dp),
                        )
                    }

                    val videoItem = items.getOrNull(pagerState.settledPage)?.takeIf { it.isVideo }
                    if (isCurrentVideo && videoItem != null) {
                        // Either side of the action bar, level with it.
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 16.dp, bottom = 80.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            SpeedPill(
                                speed = playback.speed,
                                onClick = {
                                    interactWithControls()
                                    playback.cycleSpeed()
                                },
                            )
                            if (onMinimize != null) {
                                PillIconButton(
                                    icon = Icons.Filled.PictureInPictureAlt,
                                    contentDescription = "Miniplayer",
                                    onClick = { onMinimize(videoItem) },
                                )
                            }
                        }
                    }

                    // Bottom-center action bar: under the scrubber on videos,
                    // near the bottom edge on photos.
                    val actionItem = items.getOrNull(pagerState.settledPage)
                    if (actionItem != null) {
                        ViewerActionBar(
                            isFavorite = isFavorite(actionItem),
                            onShare = {
                                interactWithControls()
                                onShare(actionItem)
                            },
                            onFavorite = {
                                interactWithControls()
                                onFavorite(actionItem)
                            }.takeIf { actionItem.inLibrary },
                            onTrash = {
                                interactWithControls()
                                requestTrash(actionItem)
                            }.takeIf { actionItem.inLibrary },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    bottom = if (isCurrentVideo) 76.dp else 20.dp,
                                ),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = playback.boosted,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 20.dp),
                enter = Motion.fadeEnter,
                exit = Motion.fadeExit,
            ) {
                PillLabel(
                    text = PlaybackMath.speedLabel(PlaybackMath.HOLD_SPEED),
                    icon = Icons.Filled.FastForward,
                    iconSize = 16.dp,
                    height = 32.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                )
            }
        },
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !zoomed,
            beyondViewportPageCount = 1,
            key = { Favorites.keyFor(items[it]) },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items[page]
            val onSingleTap = {
                if (controlsVisible) {
                    controlsVisible = false
                } else {
                    interactWithControls()
                }
            }
            if (item.isVideo) {
                VideoPage(
                    item = item,
                    page = page,
                    isActive = page == pagerState.settledPage,
                    playback = playback,
                    zoomStates = zoomStates,
                    onSingleTap = onSingleTap,
                    onMinimize = { onMinimize?.invoke(item) ?: onBack() },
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
    }
}

/** Page position; while zoomed, how far. Reads the zoom here so only this pill updates. */
@Composable
private fun CounterPill(
    zoomState: ZoomableState?,
    counter: String?,
    modifier: Modifier = Modifier,
) {
    val zoom = zoomState?.contentTransformation
        ?.takeIf { it.isSpecified }
        ?.let { Labels.zoomBadge(it.scaleMetadata.userZoom) }
    PillLabel(
        text = zoom ?: counter ?: return,
        modifier = modifier,
        height = 44.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        containerColor = if (zoom != null) Accent else null,
        contentColor = if (zoom != null) OnAccent else TextPrimary,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Telephoto counts zoom in image pixels, so 2.5 would be a different zoom for every
 * photo size. Multiplying by this makes it 2.5 times the fitted picture instead.
 */
private fun ZoomableState.fitScale(): Float =
    contentTransformation.takeIf { it.isSpecified }
        ?.scaleMetadata?.initialScale?.scaleX?.takeIf { it > 0f } ?: 1f

/** Zooms up to [MAX_ZOOM] times the fitted picture, or to full resolution if that is more. */
@Composable
private fun rememberFittedZoomState(): ZoomableState {
    var maxZoomFactor by remember { mutableFloatStateOf(MAX_ZOOM) }
    val state = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = maxZoomFactor))
    LaunchedEffect(state) {
        snapshotFlow { state.fitScale() }.collect { maxZoomFactor = maxOf(MAX_ZOOM * it, 1f) }
    }
    return state
}

@Composable
private fun PhotoPage(
    item: MediaItem,
    page: Int,
    zoomStates: MutableMap<Int, ZoomableState>,
    onSingleTap: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val doubleTapZoom by rememberUpdatedState(LocalSettings.current.doubleTapZoom)
    val zoomableState = rememberFittedZoomState()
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
                    state.resetZoom(Motion.doubleTapZoom)
                } else {
                    state.zoomTo(doubleTapZoom * state.fitScale(), centroid, Motion.doubleTapZoom)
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
    playback: PlaybackViewModel,
    zoomStates: MutableMap<Int, ZoomableState>,
    onSingleTap: () -> Unit,
    onMinimize: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val doubleTapZoom by rememberUpdatedState(LocalSettings.current.doubleTapZoom)
    val zoomableState = rememberFittedZoomState()
    SideEffect {
        zoomStates[page] = zoomableState
    }

    // The decoder's size once known; MediaStore's is only a first guess.
    val displaySize = playback.displaySize(item)
    val aspect = displaySize?.let { it.width / it.height } ?: videoAspect(item)

    // Feed telephoto the same shape so FIT pan/zoom bounds match the picture. The
    // picture already fills the page, so describe it as larger than any screen:
    // telephoto would enlarge a low-resolution size a second time.
    LaunchedEffect(displaySize) {
        if (displaySize != null) {
            zoomableState.setContentLocation(
                ZoomableContentLocation.scaledInsideAndCenterAligned(displaySize * 100f),
            )
        }
    }

    val dragY = remember { Animatable(0f) }
    val currentOnMinimize by rememberUpdatedState(onMinimize)
    val gestures = if (isActive) {
        Modifier.pointerInput(playback, zoomableState) {
            detectVideoGestures(
                isZoomed = { (zoomableState.zoomFraction ?: 0f) > ZOOM_EPSILON },
                canBoost = { playback.isPlaying },
                onBoost = { on ->
                    if (on) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    playback.setBoost(on)
                },
                onDrag = { y -> scope.launch { dragY.snapTo(y) } },
                onDragEnd = { minimize ->
                    if (minimize) {
                        currentOnMinimize()
                    } else {
                        scope.launch { dragY.animateTo(0f) }
                    }
                },
            )
        }
    } else {
        Modifier
    }

    // First frame stays as poster; the active page gets a real TextureView player.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(gestures),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - 0.5f * (dragY.value / size.height).coerceIn(0f, 1f)
                    translationY = dragY.value
                    scaleX = scale
                    scaleY = scale
                }
                .zoomable(
                    state = zoomableState,
                    onClick = { onSingleTap() },
                    onDoubleClick = { state, centroid ->
                        scope.launch {
                            val zoomed = (state.zoomFraction ?: 0f) > ZOOM_EPSILON
                            if (zoomed) {
                                state.resetZoom(Motion.doubleTapZoom)
                            } else {
                                state.zoomTo(doubleTapZoom * state.fitScale(), centroid, Motion.doubleTapZoom)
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
                    var w = maxWidth
                    var h = w / aspect
                    if (h > maxHeight) {
                        h = maxHeight
                        w = h * aspect
                    }
                    AndroidView(
                        factory = { context ->
                            TextureView(context).also { playback.surface.attach(it) }
                        },
                        onRelease = { playback.surface.detach(it) },
                        modifier = Modifier
                            .size(w, h)
                            .align(Alignment.Center),
                    )
                }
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
