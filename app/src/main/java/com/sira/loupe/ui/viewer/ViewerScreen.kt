package com.sira.loupe.ui.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.sira.loupe.data.Favorites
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
private val VideoControlColor = Color(0x8C000000) // rgba(0,0,0,0.55)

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
    val favoriteIds by viewModel.favoriteIds.collectAsState()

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
                isFavorite = { item -> Favorites.keyFor(item) in favoriteIds },
                onShare = { item -> viewModel.onShare(context, item) },
                onFavorite = viewModel::onToggleFavorite,
                onTrashConfirmed = viewModel::removeItem,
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
    isFavorite: (MediaItem) -> Boolean,
    onShare: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit,
    onTrashConfirmed: (MediaItem) -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = ViewerItems.clampIndex(startIndex, items.size),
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
            item.isVideo,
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

    // ---- playback state polling (scrubber + play/pause icon) ----
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var rotationMode by rememberSaveable { mutableStateOf(ViewerRotation.Auto) }
    val autoHide = remember { ControlsAutoHide() }

    LaunchedEffect(Unit) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            isPlaying = player.isPlaying
            delay(250)
        }
    }

    LaunchedEffect(muted) {
        player.volume = if (muted) 0f else 1f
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

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = currentZoom <= ZOOM_EPSILON,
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

        val isCurrentVideo =
            items.getOrNull(pagerState.currentPage)?.isVideo == true

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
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
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isCurrentVideo) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(VideoControlColor)
                                    .clickable {
                                        interactWithControls()
                                        muted = !muted
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (muted) {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = if (muted) "Unmute" else "Mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                        }
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(50))
                                .background(VideoControlColor)
                                .clickable {
                                    interactWithControls()
                                    rotationMode = rotationMode.next()
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.ScreenRotation,
                                    contentDescription = "Rotation",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = rotationMode.label,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                if (isCurrentVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(VideoControlColor)
                            .clickable {
                                interactWithControls()
                                if (player.isPlaying) player.pause() else player.play()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) {
                                Icons.Filled.Pause
                            } else {
                                Icons.Filled.PlayArrow
                            },
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    ScrubberPill(
                        positionMs = positionMs,
                        durationMs = durationMs,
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
                        },
                        onTrash = {
                            interactWithControls()
                            requestTrash(actionItem)
                        },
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
                    // media3 reports display-oriented dims; rotation is applied internally.
                    zoomableState.setContentLocation(
                        ZoomableContentLocation.scaledInsideAndCenterAligned(
                            Size(vs.width.toFloat(), vs.height.toFloat()),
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
