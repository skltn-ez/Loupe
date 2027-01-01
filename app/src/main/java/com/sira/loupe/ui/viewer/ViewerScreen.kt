package com.sira.loupe.ui.viewer

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.sira.loupe.LoupeApp
import com.sira.loupe.R
import com.sira.loupe.data.CropPreview
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.PhotoCutter
import com.sira.loupe.data.PhotoReader
import com.sira.loupe.data.PhotoSaver
import com.sira.loupe.data.VideoCutter
import com.sira.loupe.data.ViewerItems
import com.sira.loupe.ui.components.BarePlate
import com.sira.loupe.ui.components.DarkPlate
import com.sira.loupe.ui.components.GlassScreen
import com.sira.loupe.ui.components.LightPlate
import com.sira.loupe.ui.components.LocalPlate
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.Plate
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.thumbnailKey
import com.sira.loupe.ui.copyText
import com.sira.loupe.ui.joinWifi
import com.sira.loupe.ui.openLink
import com.sira.loupe.ui.player.MiniVideo
import com.sira.loupe.ui.player.PlaybackMath
import com.sira.loupe.ui.player.PlaybackViewModel
import com.sira.loupe.ui.player.detectViewerGestures
import com.sira.loupe.ui.settings.rotationIconId
import com.sira.loupe.ui.shareMedia
import com.sira.loupe.ui.shareText
import com.sira.loupe.ui.theme.FlyBack
import com.sira.loupe.ui.theme.LocalGrowOrigins
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.theme.flyBack
import com.sira.loupe.ui.viewer.crop.CropEditor
import com.sira.loupe.ui.viewer.crop.CropState
import com.sira.loupe.ui.viewer.crop.CropVideo
import com.sira.loupe.ui.viewer.frame.Box4
import com.sira.loupe.ui.viewer.frame.FrameEditor
import com.sira.loupe.ui.viewer.frame.FrameMath
import com.sira.loupe.ui.viewer.frame.FrameView
import com.sira.loupe.ui.viewer.frame.LockMenu
import com.sira.loupe.ui.viewer.frame.VideoFrameState
import com.sira.loupe.ui.viewer.text.ReaderLayer
import com.sira.loupe.ui.viewer.text.ReaderState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable

private const val MAX_ZOOM = 6f
private const val ZOOM_EPSILON = 0.001f

/** Share of a page's width within which the pager counts as still. */
private const val REST_OFFSET = 0.01f

/** The pager came to rest on [page]. A new one every time, also for the same page. */
private class PagerRest(val page: Int)

/** On a phone held sideways the strip would reach the buttons in the middle. */
internal val STRIP_MIN_HEIGHT = 480.dp

/** The viewer's pills: light or dark as the theme is, over a page that is always black. */
@Composable
internal fun viewerPlate(): Plate = if (LocalSkin.current.isLight) LightPlate else DarkPlate

/** The viewer has surely faded in by then. */
private const val FADED_IN_MS = 300L

/** How long a video may take to start before it counts as paused. */
private const val STRIP_WAIT_MS = 250L

/** Pixels, more than any screen has. */
private const val HUGE = 100_000f

@Composable
fun ViewerScreen(
    source: String,
    startKey: Long,
    playback: PlaybackViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    opened: MediaItem? = null,
    flyBack: FlyBack? = null,
) {
    val context = LocalContext.current
    val growOrigins = LocalGrowOrigins.current
    val repository = (context.applicationContext as LoupeApp).repository
    val viewModel: ViewerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ViewerViewModel(
                    repository = repository,
                    sourceKey = source,
                    opened = opened,
                    listed = growOrigins.takeItems(source),
                    onClosed = playback::onViewerClosed,
                )
            }
        },
    )
    val state by viewModel.state.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = flyBack?.groundAlpha ?: 1f) },
    ) {
        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
            state.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Nothing to show", color = Color.White.copy(alpha = 0.6f))
            }
            else -> ViewerPager(
                items = state.items,
                startKey = startKey,
                flyBack = flyBack,
                onBack = onBack,
                playback = playback,
                onOpenVideo = { item -> playback.openInViewer(item, viewModel, state.items) },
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
                onPictureShown = { item -> growOrigins.onShown(Favorites.keyFor(item)) },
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
    flyBack: FlyBack?,
    onBack: () -> Unit,
    playback: PlaybackViewModel,
    onOpenVideo: (MediaItem) -> Unit,
    onMinimize: ((MediaItem) -> Unit)?,
    onItemViewed: (MediaItem) -> Unit,
    onPictureShown: (MediaItem) -> Unit,
    isFavorite: (MediaItem) -> Boolean,
    onShare: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit,
    onTrashConfirmed: (MediaItem) -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = ViewerItems.startPage(items, startKey),
    ) { items.size }
    val scope = rememberCoroutineScope()
    val strip = rememberPhotoStripState(pagerState)
    val zoomStates = remember { mutableStateMapOf<Int, ZoomableState>() }
    val swipes = remember { mutableMapOf<Int, CloseSwipe>() }
    // A video starts with nothing over it; a tap brings up its controls.
    var controlsVisible by rememberSaveable {
        mutableStateOf(items.getOrNull(pagerState.currentPage)?.isVideo != true)
    }

    val frameStore = (LocalContext.current.applicationContext as LoupeApp).frameStore
    val frames = remember { mutableMapOf<Long, VideoFrameState>() }
    fun frameOf(item: MediaItem): VideoFrameState {
        val key = Favorites.keyFor(item)
        // Files from other apps have no key of their own to remember a frame by.
        val lasting = item.inLibrary
        return frames.getOrPut(key) {
            VideoFrameState(
                locked = if (lasting) frameStore.get(key) else null,
                onSave = { if (lasting) frameStore.set(key, it) },
            )
        }
    }
    val currentVideo = items.getOrNull(pagerState.currentPage)?.takeIf { it.isVideo }
    val currentFrame = currentVideo?.let(::frameOf)
    val editingFrame = currentFrame?.view == FrameView.Editing
    var lockMenuOpen by remember { mutableStateOf(false) }
    var detailsOf by remember { mutableStateOf<MediaItem?>(null) }
    var toast by remember { mutableStateOf<ViewerToast?>(null) }
    var savedPhoto by remember { mutableStateOf<SavedPhoto?>(null) }
    var viewedPhoto by remember { mutableStateOf<SavedPhoto?>(null) }

    val view = LocalView.current
    val activity = remember { view.context.findActivity() }
    // Not while the picture still grows out of the grid: that would move up without them.
    var barsMayHide by rememberSaveable { mutableStateOf(false) }
    val growOrigins = LocalGrowOrigins.current
    LaunchedEffect(Unit) {
        // Without a picture on its way the viewer only fades in.
        delay(FADED_IN_MS)
        snapshotFlow { growOrigins.opening }.first { it == null }
        barsMayHide = true
    }
    val isLeaving by remember(flyBack) { derivedStateOf { (flyBack?.share ?: 0f) > 0f } }
    val barsVisible = controlsVisible || !barsMayHide || isLeaving
    DisposableEffect(barsVisible, activity) {
        val controller = activity?.let {
            WindowCompat.getInsetsController(it.window, view)
        }
        if (barsVisible) {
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

    // The settled page can change while pages still slide, so what they show waits for this.
    var rest by remember { mutableStateOf(PagerRest(pagerState.currentPage)) }
    LaunchedEffect(pagerState) {
        snapshotFlow {
            !pagerState.isScrollInProgress &&
                abs(pagerState.currentPageOffsetFraction) < REST_OFFSET
        }.collect { resting -> if (resting) rest = PagerRest(pagerState.currentPage) }
    }

    // Once swiped away, the previous page's zoom goes back to 1x, and so does its frame.
    LaunchedEffect(rest, items.size) {
        val settled = rest.page
        zoomStates.forEach { (page, zoomState) ->
            if (page != settled) {
                scope.launch { zoomState.resetZoom() }
            }
        }
        val settledKey = items.getOrNull(settled)?.let(Favorites::keyFor)
        frames.forEach { (key, frame) -> if (key != settledKey) frame.reset() }
    }
    LaunchedEffect(pagerState.settledPage, items.size) { lockMenuOpen = false }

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
        pendingTrash = item to strip.page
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
    // Next or previous, from the controls here, the floating window or the notification.
    val currentItems by rememberUpdatedState(items)
    DisposableEffect(playback, pagerState) {
        val onStep = { video: MediaItem ->
            val page = currentItems.indexOfFirst { it.contentUri == video.contentUri }
            if (page >= 0) {
                scope.launch {
                    if (abs(page - pagerState.currentPage) == 1 && !playback.isFloating) {
                        pagerState.animateScrollToPage(page)
                    } else {
                        pagerState.scrollToPage(page)
                    }
                }
            }
        }
        playback.onStep = onStep
        onDispose { if (playback.onStep === onStep) playback.onStep = null }
    }
    // Back in Loupe after another video was picked in the window over other apps.
    LaunchedEffect(playback.returns) {
        val video = playback.current?.takeIf { playback.hasMovedOutside && playback.mini == null }
        val page = items.indexOfFirst { it.contentUri == video?.contentUri }
        if (page < 0) return@LaunchedEffect
        val wasPlaying = player.playWhenReady
        pagerState.scrollToPage(page)
        // Any scroll pauses the video, one frame later.
        repeat(2) { withFrameNanos {} }
        if (wasPlaying) player.play()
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
    var cropping by remember { mutableStateOf(false) }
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
            val busy = isScrubbing || lockMenuOpen || detailsOf != null || cropping
            if (autoHide.shouldHide(SystemClock.elapsedRealtime(), isPlaying, busy)) {
                controlsVisible = false
            }
        }
    }

    fun interactWithControls() {
        autoHide.onInteraction(SystemClock.elapsedRealtime())
        controlsVisible = true
    }

    // Swiped to, a video is bare as when it is opened, and a photo has its controls as it had them
    // before. Picked in the strip, everything stays, so that the strip can go on.
    var byStrip by remember { mutableStateOf(false) }
    var photoControls by rememberSaveable { mutableStateOf(true) }
    var onVideo by rememberSaveable { mutableStateOf(currentVideo != null) }
    LaunchedEffect(pagerState.settledPage, items.size) {
        val isVideo = items.getOrNull(pagerState.settledPage)?.isVideo == true
        if (isVideo == onVideo) return@LaunchedEffect
        onVideo = isVideo
        if (isVideo) photoControls = controlsVisible
        if (!byStrip) controlsVisible = if (isVideo) false else photoControls
    }

    // On a video the strip comes with a pause, and leaves on play or with the controls. It stays
    // while pages slide, as a video stops for that too, and while it is being used.
    var stripShown by remember { mutableStateOf(currentVideo == null) }
    LaunchedEffect(
        controlsVisible, currentVideo == null, playback.wantsToPlay, pagerState.isScrollInProgress,
    ) {
        if (!controlsVisible) byStrip = false
        if (pagerState.isScrollInProgress) return@LaunchedEffect
        if (currentVideo == null) {
            stripShown = true
        } else if (!playback.wantsToPlay) {
            // A page that just settled starts to play in a moment.
            delay(STRIP_WAIT_MS)
            stripShown = true
        } else if (!byStrip) {
            stripShown = false
        }
    }

    // 1 on a video, whose controls have no pills, and 0 on a photo.
    val bare = animateFloatAsState(if (currentVideo != null) 1f else 0f, label = "bare")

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

    // ---- frame lock ----
    fun startFraming(frame: VideoFrameState) {
        val zoomState = zoomStates[pagerState.currentPage]
        val visible = frame.visible(zoomState?.contentTransformation)
        lockMenuOpen = false
        savedPhoto = null
        toast = null
        controlsVisible = false
        // Both springs together carry the picture from where it is to its place in the box.
        frame.edit(scope, visible)
        scope.launch { zoomState?.resetZoom(Motion.frame) }
    }

    fun stopFraming(frame: VideoFrameState, lock: Boolean) {
        if (lock) {
            frame.lock(scope)
            toast = ViewerToast("Locked. Double-tap to see it all", R.drawable.ic_lock)
        } else {
            frame.cancelEdit(scope)
        }
        interactWithControls()
    }

    fun showLockedFrame(frame: VideoFrameState) {
        interactWithControls()
        if (frame.view == FrameView.Whole) frame.toggleWhole(scope)
        scope.launch { zoomStates[pagerState.currentPage]?.resetZoom(Motion.frame) }
    }

    // ---- save what is on screen as a photo ----
    var saving by remember { mutableStateOf(false) }
    /** Saves [picture] as a photo; [from] is where it is on the page. */
    fun savePart(from: Box4, picture: suspend () -> Bitmap?) {
        if (saving) return
        saving = true
        toast = null
        scope.launch {
            val still = picture()
            // Finishes even if the viewer closes right after the tap.
            val saved = still != null && withContext(NonCancellable) {
                // Android can't draw very large pictures, so what is shown is smaller.
                val shown = withContext(Dispatchers.Default) { PhotoSaver.shrink(still) }
                savedPhoto = SavedPhoto(shown.asImageBitmap(), still.width, still.height, from)
                PhotoSaver.save(context, still)
            }
            if (!saved) {
                savedPhoto = null
                viewedPhoto = null
                toast = ViewerToast("The photo couldn't be saved", R.drawable.ic_close)
            }
            saving = false
        }
    }

    fun saveFrame(item: MediaItem, frame: VideoFrameState) {
        val size = playback.displaySize(item)
        if (saving || size == null) return
        val zoom = zoomStates[pagerState.currentPage]?.contentTransformation
        val part = frame.visible(zoom)
        val from = FrameMath.part(part, frame.shown(zoom))
        val picture = playback.surface.picture(size.width.roundToInt(), size.height.roundToInt())
            ?: return
        savePart(from) { withContext(Dispatchers.Default) { PhotoSaver.crop(picture, part) } }
    }

    fun savePhotoPart(item: MediaItem) {
        val bounds = zoomStates[pagerState.currentPage]?.transformedContentBounds ?: return
        val page = pagerState.layoutInfo.viewportSize
        val shown = Box4(bounds.left, bounds.top, bounds.width, bounds.height)
        val part = FrameMath.visible(shown, page.width.toFloat(), page.height.toFloat())
        savePart(FrameMath.part(part, shown)) {
            PhotoCutter.part(context, Uri.parse(item.contentUri), part)
        }
    }

    /** Where the picture is on the screen, moved by a zoom and by a swipe down. */
    fun pictureOnScreen(page: Size): Box4? {
        val item = items.getOrNull(pagerState.currentPage) ?: return null
        val zoom = zoomStates[pagerState.currentPage]
        val shown = if (item.isVideo) {
            val frame = frameOf(item)
            val placed = frame.shown(zoom?.contentTransformation)
            FrameMath.part(frame.visible(zoom?.contentTransformation), placed)
        } else {
            zoom?.transformedContentBounds?.let { Box4(it.left, it.top, it.width, it.height) }
        } ?: return null
        if (shown.width <= 0f || shown.height <= 0f) return null
        val seen = FrameMath.part(FrameMath.visible(shown, page.width, page.height), shown)
        return swipes[pagerState.currentPage]?.moved(seen, page) ?: seen
    }

    /** Not the settled page's, which lags behind while pages slide. */
    fun shownItem(): MediaItem? = currentItems.getOrNull(strip.page)

    fun showsPart(item: MediaItem): Boolean =
        zoomed || (item.isVideo && frameOf(item).view == FrameView.Locked)

    /** A button that finds its item when tapped: a page may have come since it was drawn. */
    fun onShown(act: (MediaItem) -> Unit): () -> Unit = {
        interactWithControls()
        shownItem()?.let(act)
    }

    // ---- crop and rotate a photo or video ----
    var crop by remember { mutableStateOf<CropState?>(null) }
    // The pager may still slide to another page after the tap.
    var cropItem by remember { mutableStateOf<MediaItem?>(null) }
    var playAfterCrop by remember { mutableStateOf(false) }
    val copyProgress by VideoCutter.progress.collectAsStateWithLifecycle()
    // The video's play and pause, for the crop's own row.
    val cropVideo = remember(playback) {
        object : CropVideo {
            // Also while it loads for a moment, as when it starts over: a tap then must still pause.
            override val isPlaying: Boolean get() = playback.wantsToPlay
            override fun togglePlay() = if (playback.wantsToPlay) playback.pause() else playback.play()
            override fun pause() = playback.pause()
            override fun seekTo(ms: Long) = playback.player.seekTo(ms)
        }
    }

    /** The size in pixels of the picture of [item], its longest side at most [side]. */
    fun frameSize(item: MediaItem, side: Float): Pair<Int, Int>? {
        val size = playback.displaySize(item) ?: return null
        val share = (side / size.maxDimension).coerceAtMost(1f)
        return (size.width * share).roundToInt().coerceAtLeast(1) to
            (size.height * share).roundToInt().coerceAtLeast(1)
    }

    /** The picture on screen of [item], its longest side at most [side] pixels. */
    fun framePicture(item: MediaItem, side: Float): Bitmap? {
        val (width, height) = frameSize(item, side) ?: return null
        return playback.surface.picture(width, height)
    }

    fun startVideoCrop(item: MediaItem) {
        if (cropping) return
        if (copyProgress != null) {
            toast = ViewerToast("Still saving the last copy", R.drawable.ic_crop)
            return
        }
        val size = playback.displaySize(item) ?: return
        val picture = framePicture(item, CROP_PREVIEW_SIDE) ?: return
        cropping = true
        savedPhoto = null
        toast = null
        playAfterCrop = player.playWhenReady
        player.pause()
        frameOf(item).let { if (it.view == FrameView.Locked) it.toggleWhole(scope) }
        scope.launch { zoomStates[pagerState.currentPage]?.resetZoom(Motion.frame) }
        cropItem = item
        crop = CropState(
            CropPreview(picture, size.width.roundToInt(), size.height.roundToInt()),
            scope,
            durationMs = player.duration.coerceAtLeast(0L),
            startMs = player.currentPosition.coerceAtLeast(0L),
        )
    }

    fun startCrop(item: MediaItem) {
        if (item.isVideo) return startVideoCrop(item)
        if (cropping) return
        cropping = true
        savedPhoto = null
        toast = null
        scope.launch {
            launch { zoomStates[pagerState.currentPage]?.resetZoom(Motion.frame) }
            val preview = PhotoCutter.preview(context, Uri.parse(item.contentUri))
            if (preview == null) {
                cropping = false
                toast = ViewerToast("This photo can't be cropped", R.drawable.ic_close)
            } else {
                cropItem = item
                crop = CropState(preview, scope)
            }
        }
    }

    fun stopCrop(state: CropState) {
        if (state.isClosing) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (state.isTimed) player.pause()
            state.close()
            crop = null
            cropping = false
            if (playAfterCrop) player.play()
            playAfterCrop = false
            interactWithControls()
        }
    }

    // Loupe is left with the video still, or it would go on in a window over other apps.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (cropping) player.pause() }

    // A video's crop follows its playback: each area takes over when the video reaches it.
    LaunchedEffect(crop) {
        val state = crop ?: return@LaunchedEffect
        val item = cropItem ?: return@LaunchedEffect
        if (!state.isTimed) return@LaunchedEffect
        val surface = playback.surface
        var stamp = surface.frameStamp()
        var changedAt = 0L
        var settled = true
        // Two live bitmaps take turns, so the one on screen is never written to.
        var live: Array<Bitmap>? = null
        var turn = 0
        var copiedAt: Long? = null
        while (!state.isClosing) {
            val now = withFrameNanos { it }
            if (player.isPlaying) state.seek(player.currentPosition)
            val frame = surface.frameStamp()
            val last = copiedAt
            if (frame != null && frame != stamp && (last == null || now - last >= LIVE_GAP_NANOS)) {
                stamp = frame
                changedAt = now
                copiedAt = now
                settled = false
                if (live == null) {
                    live = frameSize(item, CROP_LIVE_SIDE)?.let { (width, height) ->
                        Array(2) { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
                    }
                }
                live?.let { shelf ->
                    if (surface.copyPicture(shelf[turn])) {
                        state.showPicture(shelf[turn])
                        turn = 1 - turn
                    }
                }
            } else if (!settled && now - changedAt >= SETTLE_NANOS) {
                settled = true
                framePicture(item, CROP_PREVIEW_SIDE)?.let(state::showPicture)
            }
        }
    }

    fun saveCrop(item: MediaItem, state: CropState) {
        if (saving || state.isClosing) return
        saving = true
        if (item.isVideo) {
            val cuts = state.cuts()
            // The phone may not manage to play and save at once.
            playAfterCrop = false
            stopCrop(state)
            scope.launch {
                // Finishes even if the viewer closes meanwhile.
                withContext(NonCancellable) {
                    val saved = VideoCutter.saveCopy(
                        context, Uri.parse(item.contentUri), cuts, state.photoWidth, state.photoHeight,
                    )
                    val note = if (saved) {
                        "Saved as a copy. The original is unchanged"
                    } else {
                        "The copy couldn't be saved"
                    }
                    if (scope.isActive) {
                        val icon = if (saved) R.drawable.ic_crop else R.drawable.ic_close
                        toast = ViewerToast(note, icon)
                    } else {
                        Toast.makeText(context.applicationContext, note, Toast.LENGTH_LONG).show()
                    }
                }
                saving = false
            }
            return
        }
        val cut = state.cut()
        // The phone may not manage to play and save at once.
        playAfterCrop = false
        stopCrop(state)
        toast = ViewerToast("Saving a copy", R.drawable.ic_crop)
        scope.launch {
            // Finishes even if the viewer closes right after the tap.
            val saved = withContext(NonCancellable) {
                PhotoCutter.saveCopy(context, Uri.parse(item.contentUri), cut)
            }
            toast = if (saved) {
                ViewerToast("Saved as a copy. The original is unchanged", R.drawable.ic_crop)
            } else {
                ViewerToast("The copy couldn't be saved", R.drawable.ic_close)
            }
            saving = false
        }
    }

    // ---- text and QR codes in a photo ----
    val haptics = LocalHapticFeedback.current
    // Android says itself how joining went.
    val wifiPanel = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    val reader = remember(pagerState, context) {
        ReaderState(
            scope = scope,
            photoOnPage = { zoomStates[pagerState.currentPage]?.transformedContentBounds },
            read = { uri, onDownload -> PhotoReader.read(context, Uri.parse(uri), onDownload) },
            onFound = {
                savedPhoto = null
                toast = null
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onNothing = { toast = ViewerToast(it, R.drawable.ic_info) },
        )
    }
    val shownUri = items.getOrNull(pagerState.currentPage)?.contentUri
    LaunchedEffect(reader, shownUri, pagerState.isScrollInProgress) { reader.dismiss() }

    BackHandler(enabled = reader.isActive) { reader.dismiss() }
    BackHandler(enabled = lockMenuOpen) { lockMenuOpen = false }
    BackHandler(enabled = editingFrame) { currentFrame?.let { stopFraming(it, lock = false) } }

    GlassScreen(
        // The black ground is below, where it can fade on its own.
        background = Color.Transparent,
        plate = viewerPlate(),
        overlayAlpha = { flyBack?.buttonsAlpha ?: 1f },
        overlay = {
            AnimatedVisibility(
                visible = controlsVisible && !playback.boosted && !editingFrame && !cropping &&
                    !reader.isActive &&
                    !playback.isFloating && !playback.isStartingToFloat,
                modifier = Modifier.fillMaxSize(),
                enter = Motion.fadeEnter,
                exit = Motion.fadeExit,
            ) {
                CompositionLocalProvider(
                    LocalPlate provides if (currentVideo != null) BarePlate else viewerPlate(),
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize().videoDim { bare.value }) {
                        val hasStrip = items.size > 1 && maxHeight >= STRIP_MIN_HEIGHT
                        TopControls(
                            zoomState = zoomStates[pagerState.currentPage],
                            zoomed = zoomed,
                            frame = currentFrame,
                            rotation = rotationMode,
                            onBack = onBack,
                            onLock = { currentFrame?.let(::startFraming) },
                            onOpenLockMenu = {
                                savedPhoto = null
                                toast = null
                                lockMenuOpen = true
                            },
                            onBackToFrame = { currentFrame?.let(::showLockedFrame) },
                            onRotate = {
                                interactWithControls()
                                rotationMode = rotationMode.next()
                                savedPhoto = null
                                toast = ViewerToast(rotationMode.note, rotationIconId(rotationMode))
                            },
                            muted = playback.muted,
                            onToggleMute = {
                                interactWithControls()
                                playback.toggleMute()
                            }.takeIf { currentVideo != null },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .animateEnterExit(Motion.controlsTopEnter, Motion.controlsTopExit),
                        )

                        if (currentVideo != null) {
                            PlayControls(
                                isPlaying = isPlaying,
                                onTogglePlay = {
                                    interactWithControls()
                                    byStrip = false
                                    stripShown = isPlaying
                                    playback.togglePlay()
                                },
                                onSkip = { deltaMs ->
                                    interactWithControls()
                                    playback.skip(deltaMs)
                                },
                                onPrevious = {
                                    interactWithControls()
                                    playback.step(-1)
                                }.takeIf { playback.hasPrevious },
                                onNext = {
                                    interactWithControls()
                                    playback.step(1)
                                }.takeIf { playback.hasNext },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .animateEnterExit(
                                        enter = scaleIn(initialScale = 0.9f),
                                        exit = scaleOut(targetScale = 0.9f),
                                    ),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .animateEnterExit(Motion.controlsBottomEnter, Motion.controlsBottomExit)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (hasStrip) {
                                AnimatedVisibility(
                                    visible = stripShown,
                                    enter = Motion.fadeEnter,
                                    exit = Motion.fadeExit,
                                ) {
                                    PhotoStrip(
                                        items = items,
                                        state = strip,
                                        onTouch = {
                                            byStrip = true
                                            interactWithControls()
                                        },
                                    )
                                }
                            }
                            if (currentVideo != null) {
                                Scrubber(
                                    position = { positionMs },
                                    duration = { durationMs },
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
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                            }
                            val shownItem = shownItem()
                            if (shownItem != null) {
                                // What is on screen is already a crop: a tap keeps just that.
                                val savesPart = showsPart(shownItem)
                                ViewerActionBar(
                                    modifier = Modifier
                                        .padding(horizontal = if (currentVideo != null) 6.dp else 16.dp),
                                    spread = currentVideo != null,
                                    isFavorite = isFavorite(shownItem),
                                    onShare = onShown(onShare),
                                    onFavorite = onShown(onFavorite).takeIf { shownItem.inLibrary },
                                    onTrash = onShown(::requestTrash).takeIf { shownItem.inLibrary },
                                    onCrop = onShown { item ->
                                        when {
                                            !showsPart(item) -> startCrop(item)
                                            item.isVideo -> saveFrame(item, frameOf(item))
                                            else -> savePhotoPart(item)
                                        }
                                    },
                                    onEdit = onShown(::startCrop),
                                    savesPart = savesPart,
                                    onMinimize = if (currentVideo != null && onMinimize != null) {
                                        { onMinimize(currentVideo) }
                                    } else {
                                        null
                                    },
                                    onDetails = onShown { item ->
                                        savedPhoto = null
                                        detailsOf = item
                                    },
                                )
                            }
                        }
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
                    height = 32.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                )
            }

            AnimatedVisibility(editingFrame, enter = Motion.fadeEnter, exit = Motion.fadeExit) {
                if (currentFrame != null) {
                    FrameEditor(
                        state = currentFrame,
                        onCancel = { stopFraming(currentFrame, lock = false) },
                        onLock = { stopFraming(currentFrame, lock = true) },
                    )
                }
            }
            val cropState = crop
            val cropped = cropItem
            if (cropState != null && cropped != null) {
                CropEditor(
                    state = cropState,
                    onCancel = { stopCrop(cropState) },
                    onSave = { saveCrop(cropped, cropState) },
                    video = cropVideo.takeIf { cropped.isVideo },
                )
            }
            ReaderLayer(
                state = reader,
                onCopy = { text, isSecret ->
                    copyText(context, text, isSecret)
                    reader.dismiss()
                },
                onShare = { text ->
                    shareText(context, text)
                    reader.dismiss()
                },
                onOpen = { link ->
                    if (openLink(context, link)) {
                        reader.dismiss()
                    } else {
                        toast = ViewerToast("No app here can open this link", R.drawable.ic_close)
                    }
                },
                onJoin = { wifi ->
                    try {
                        wifiPanel.launch(joinWifi(wifi))
                        reader.dismiss()
                    } catch (_: ActivityNotFoundException) {
                        toast = ViewerToast("This phone can't join Wi-Fi from here", R.drawable.ic_close)
                    }
                },
            )
            LockMenu(
                visible = lockMenuOpen,
                onDismiss = { lockMenuOpen = false },
                onShowWhole = {
                    lockMenuOpen = false
                    interactWithControls()
                    currentFrame?.toggleWhole(scope)
                },
                onChange = { currentFrame?.let(::startFraming) },
                onUnlock = {
                    lockMenuOpen = false
                    interactWithControls()
                    currentFrame?.unlock(scope)
                },
            )
            ViewerToastPill(
                toast = toast ?: reader.note?.let { ViewerToast(it, R.drawable.ic_info) }
                    ?: copyProgress?.let {
                        // In steps, so that a screen reader isn't talking all the time.
                        ViewerToast("Saving a copy, ${it / 10 * 10}%", R.drawable.ic_crop)
                    },
                onGone = { toast = null },
            )
            SavedPhotoNote(
                photo = savedPhoto,
                onView = {
                    viewedPhoto = savedPhoto
                    savedPhoto = null
                    player.pause()
                },
                onGone = { savedPhoto = null },
            )
            DetailsSheet(
                item = detailsOf,
                shownSize = detailsOf?.let(playback::displaySize),
                onDismiss = {
                    detailsOf = null
                    // Swiped up from a bare video, it goes back to that.
                    if (controlsVisible) interactWithControls()
                },
            )
            SavedPhotoPage(viewedPhoto, onClose = { viewedPhoto = null })
        },
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !zoomed && !editingFrame && !cropping,
            beyondViewportPageCount = 1,
            key = { Favorites.keyFor(items[it]) },
            modifier = Modifier
                .fillMaxSize()
                .let { pager ->
                    if (flyBack == null) return@let pager
                    pager.flyBack(flyBack, onlyPicture = true, fadeFrom = 0.95f) { page, _ ->
                        pictureOnScreen(page)
                    }
                },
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
                    rest = rest,
                    frame = frameOf(item),
                    playback = playback,
                    zoomStates = zoomStates,
                    swipes = swipes,
                    onSingleTap = onSingleTap,
                    onClose = onBack,
                    onDetails = {
                        savedPhoto = null
                        detailsOf = item
                    },
                    onShown = { onPictureShown(item) },
                )
            } else {
                PhotoPage(
                    item = item,
                    page = page,
                    isActive = page == pagerState.settledPage,
                    zoomStates = zoomStates,
                    swipes = swipes,
                    reader = reader,
                    onSingleTap = { if (!reader.dismiss()) onSingleTap() },
                    onClose = onBack,
                    onShown = { onPictureShown(item) },
                )
            }
        }
    }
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

/** The picture itself, with its thumbnail in its place until it has loaded. */
@Composable
internal fun rememberFullPicture(item: MediaItem): ImageRequest {
    val context = LocalContext.current
    return remember(context, item.contentUri) {
        ImageRequest.Builder(context)
            .data(item.contentUri)
            .placeholderMemoryCacheKey(thumbnailKey(item.contentUri))
            .build()
    }
}

@Composable
private fun PhotoPage(
    item: MediaItem,
    page: Int,
    isActive: Boolean,
    zoomStates: MutableMap<Int, ZoomableState>,
    swipes: MutableMap<Int, CloseSwipe>,
    reader: ReaderState,
    onSingleTap: () -> Unit,
    onClose: () -> Unit,
    /** There is a picture on the page, if only a small one at first. */
    onShown: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val doubleTapZoom by rememberUpdatedState(LocalSettings.current.doubleTapZoom)
    val zoomableState = rememberFittedZoomState()
    val imageState = rememberZoomableImageState(zoomableState)
    val swipe = rememberCloseSwipe(onClose)
    SideEffect { swipes[page] = swipe }
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(imageState) {
        snapshotFlow { imageState.isImageDisplayed || imageState.isPlaceholderDisplayed }
            .collect { shown -> if (shown) currentOnShown() }
    }

    SideEffect {
        zoomStates[page] = zoomableState
    }

    // Outside the moving layer, so the finger's position stays put while the photo follows it.
    // No swipe while text or a code is selected: dragging a handle down must not close the photo.
    val gestures = if (isActive) {
        Modifier.pointerInput(zoomableState, reader) {
            detectViewerGestures(
                canClose = { (zoomableState.zoomFraction ?: 0f) <= ZOOM_EPSILON && !reader.isActive },
                onDrag = swipe::drag,
                onDragEnd = swipe::end,
            )
        }
    } else {
        Modifier
    }

    val reach = with(LocalDensity.current) { TEXT_REACH.toPx() }
    ZoomableAsyncImage(
        model = rememberFullPicture(item),
        state = imageState,
        contentDescription = null,
        modifier = Modifier
            .fillMaxSize()
            .then(gestures)
            .followsSwipe(swipe)
            .pointerInput(reader) { with(reader) { followFingers() } },
        onClick = { onSingleTap() },
        onLongClick = { at -> reader.press(item.contentUri, at, reach) },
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
    rest: PagerRest,
    frame: VideoFrameState,
    playback: PlaybackViewModel,
    zoomStates: MutableMap<Int, ZoomableState>,
    swipes: MutableMap<Int, CloseSwipe>,
    onSingleTap: () -> Unit,
    onClose: () -> Unit,
    onDetails: () -> Unit,
    onShown: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val doubleTapZoom by rememberUpdatedState(LocalSettings.current.doubleTapZoom)
    val zoomableState = rememberFittedZoomState()
    SideEffect {
        zoomStates[page] = zoomableState
    }

    // The decoder's size once known; MediaStore's is only a first guess. Kept when the player
    // moves on, so that the page slides away in the same shape.
    var displaySize by remember { mutableStateOf<Size?>(null) }
    playback.displaySize(item)?.let { if (it != displaySize) displaySize = it }

    // The page gets the player only once that has its video: given a view earlier, it draws the
    // video it still holds there. Swiped away, the view keeps its last picture until the page
    // is off the screen.
    val isLive = isActive && playback.isLoaded(item) && playback.mini == null
    var hasPicture by remember { mutableStateOf(false) }
    if (isLive && !hasPicture) hasPicture = true
    LaunchedEffect(rest) { if (rest.page != page) hasPicture = false }

    val aspect = displaySize?.let { it.width / it.height } ?: videoAspect(item)

    // Where Android floats the video from when Loupe is left.
    if (isLive) {
        LaunchedEffect(playback, frame) {
            snapshotFlow { frame.placeOnPage }.collect { playback.place = it }
        }
    }

    // Feed telephoto the shape on show so that pan and zoom bounds match the picture. The
    // picture already fills the page, so describe it as larger than any screen:
    // telephoto would enlarge a low-resolution size a second time.
    LaunchedEffect(displaySize != null, frame.shownAspect) {
        if (displaySize != null || frame.view == FrameView.Locked) {
            zoomableState.setContentLocation(
                ZoomableContentLocation.scaledInsideAndCenterAligned(
                    Size(HUGE * frame.shownAspect, HUGE),
                ),
            )
        }
    }

    val swipe = rememberCloseSwipe(onClose)
    SideEffect { swipes[page] = swipe }
    val currentOnDetails by rememberUpdatedState(onDetails)
    val gestures = if (isActive) {
        Modifier.pointerInput(playback, zoomableState) {
            detectViewerGestures(
                canClose = { (zoomableState.zoomFraction ?: 0f) <= ZOOM_EPSILON },
                canBoost = { playback.isPlaying },
                onBoost = { on ->
                    if (on) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    playback.setBoost(on)
                },
                onSwipeUp = { currentOnDetails() },
                onDrag = swipe::drag,
                onDragEnd = swipe::end,
            )
        }
    } else {
        Modifier
    }

    // First frame stays as poster; the active page gets a real TextureView player.
    val density = LocalDensity.current.density
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(gestures)
            .layout { measurable, constraints ->
                val page = measurable.measure(constraints)
                frame.layout(page.width.toFloat(), page.height.toFloat(), aspect, density)
                layout(page.width, page.height) { page.place(0, 0) }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .followsSwipe(swipe)
                .zoomable(
                    state = zoomableState,
                    onClick = { onSingleTap() },
                    onDoubleClick = { state, centroid ->
                        scope.launch {
                            val zoomed = (state.zoomFraction ?: 0f) > ZOOM_EPSILON
                            when {
                                zoomed -> state.resetZoom(Motion.doubleTapZoom)
                                frame.locked != null -> frame.toggleWhole(scope)
                                else -> state.zoomTo(
                                    doubleTapZoom * state.fitScale(),
                                    centroid,
                                    Motion.doubleTapZoom,
                                )
                            }
                        }
                    },
                )
                .then(with(frame) { Modifier.framed() }),
        ) {
            AsyncImage(
                model = rememberFullPicture(item),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onState = { if (it.painter != null) onShown() },
                modifier = Modifier.fillMaxSize(),
            )
            if (isLive || hasPicture) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    var w = maxWidth
                    var h = w / aspect
                    if (h > maxHeight) {
                        h = maxHeight
                        w = h * aspect
                    }
                    AndroidView(
                        factory = ::TextureView,
                        update = {
                            playback.returns
                            if (isLive && !playback.isInWindow) playback.surface.attach(it)
                        },
                        onRelease = { playback.surface.detach(it) },
                        modifier = Modifier
                            .size(w, h)
                            .align(Alignment.Center),
                    )
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            with(frame) { drawFrame(zoomableState.contentTransformation) }
        }
    }
}

private fun videoAspect(item: MediaItem): Float =
    if (item.width > 0 && item.height > 0) {
        item.width.toFloat() / item.height
    } else {
        16f / 9f
    }

/** How far beside a word or QR code a long press still counts as on it. */
private val TEXT_REACH = 16.dp

/** Longest side of the picture that a video is cropped on. */
private const val CROP_PREVIEW_SIDE = 2048f

/** Longest side of the picture that a video's crop shows while it plays. */
private const val CROP_LIVE_SIDE = 720f

/** Shortest time between two live pictures: about 30 a second. Frame times jitter, so not 33 ms. */
private const val LIVE_GAP_NANOS = 30_000_000L

/** How long no new frame must come before the crop shows its picture at full size. */
private const val SETTLE_NANOS = 200_000_000L
