package com.sira.loupe.ui.player

import android.graphics.Rect
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.viewinterop.AndroidView
import com.sira.loupe.R
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.loupeIcon
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val MiniShape = RoundedCornerShape(16.dp)

/** The video under it moves all the time, so its buttons go without the blur. */
private val MiniButtonFill = Color.White.copy(alpha = 0.6f)

/** Keeps the miniplayer clear of the nav bar, the back-to-top button and the viewer's bar. */
private val BottomClearance = 109.dp

/**
 * Floating video over the rest of the app. Drag to move it (it settles on the
 * nearest side), pinch it or pull its corner to resize, tap to return to the viewer.
 */
@Composable
fun MiniPlayer(
    playback: PlaybackViewModel,
    onExpand: (MiniVideo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val origin = TransformOrigin(1f, 0.85f)
    val spot = remember { MiniSpot() }
    AnimatedContent(
        targetState = playback.mini,
        modifier = modifier.fillMaxSize(),
        contentKey = { it?.item?.contentUri },
        transitionSpec = {
            (fadeIn() + scaleIn(initialScale = 0.8f, transformOrigin = origin)) togetherWith
                (fadeOut() + scaleOut(targetScale = 0.8f, transformOrigin = origin))
        },
        label = "miniplayer",
    ) { video ->
        if (video != null) {
            // Remembered so the box keeps its shape while it animates out.
            val aspect = remember(video) { playback.shownAspect(video.item) }
            MiniPlayerBox(
                aspect = aspect,
                playback = playback,
                spot = spot,
                onExpand = { if (playback.mini == video) onExpand(video) },
            )
        }
    }
}

/** Where the miniplayer is. Counted from the bottom, so that it keeps its corner when resized. */
private class MiniSpot {
    /** 0 at the left side, 1 at the right. */
    val side = Animatable(1f)

    /** Pixels up from its lowest place. */
    var lift by mutableFloatStateOf(0f)

    /** The side it is on, or was on before the finger took it. */
    var isRight by mutableStateOf(true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiniPlayerBox(
    aspect: Float,
    playback: PlaybackViewModel,
    spot: MiniSpot,
    onExpand: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
            .padding(12.dp),
    ) {
        val roomWidth = maxWidth.value
        val roomHeight = (maxHeight - BottomClearance).value
        fun limited(edge: Float) = PlaybackMath.limitEdge(aspect, edge, roomWidth, roomHeight)
        val edge = limited(playback.miniEdge)
        val (width, height) = PlaybackMath.miniSize(aspect, edge)
        val room by rememberUpdatedState(
            with(LocalDensity.current) {
                Offset(
                    x = (constraints.maxWidth - width.dp.toPx()).coerceAtLeast(0f),
                    y = (constraints.maxHeight - height.dp.toPx() - BottomClearance.toPx())
                        .coerceAtLeast(0f),
                )
            },
        )
        val limit by rememberUpdatedState(::limited)
        fun settle() {
            spot.isRight = spot.side.value >= 0.5f
            playback.saveMiniEdge()
            scope.launch {
                spot.side.animateTo(
                    if (spot.isRight) 1f else 0f,
                    spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                )
            }
        }

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (spot.side.value * room.x).roundToInt(),
                        (room.y - spot.lift.coerceAtMost(room.y)).roundToInt(),
                    )
                }
                .size(width.dp, height.dp)
                .onGloballyPositioned {
                    // In the floating window this is somewhere below it.
                    if (playback.isFloating) return@onGloballyPositioned
                    val place = it.boundsInWindow().roundToIntRect()
                        .run { Rect(left, top, right, bottom) }
                    playback.place = VideoPlace(place, aspect)
                }
                .shadow(12.dp, MiniShape)
                .clip(MiniShape)
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.09f), MiniShape)
                .pointerInput(spot) {
                    detectMoveAndPinch(
                        onMove = { pan ->
                            spot.lift = (spot.lift.coerceAtMost(room.y) - pan.y)
                                .coerceIn(0f, room.y)
                            if (room.x > 0f) {
                                val side = (spot.side.value + pan.x / room.x).coerceIn(0f, 1f)
                                scope.launch { spot.side.snapTo(side) }
                            }
                        },
                        onZoom = { zoom ->
                            playback.miniEdge = limit(limit(playback.miniEdge) * zoom)
                        },
                        onEnd = ::settle,
                    )
                }
                .clickable(onClickLabel = "Open video", onClick = onExpand),
        ) {
            MiniVideoContent(
                aspect = aspect,
                edge = edge,
                isRight = spot.isRight,
                playback = playback,
                // Over other apps, the video is shown elsewhere.
                holdsVideo = { !playback.isFloating && !playback.isInWindow },
                onClose = playback::closeMini,
                onNextSize = {
                    val next = PlaybackMath.nextEdge(edge, limited(Float.MAX_VALUE))
                    scope.launch {
                        animate(edge, next, animationSpec = spring(stiffness = 500f)) { value, _ ->
                            playback.miniEdge = value
                        }
                        playback.saveMiniEdge()
                    }
                },
                grip = Modifier.pointerInput(aspect) {
                    detectDragGestures(
                        onDragEnd = playback::saveMiniEdge,
                        onDragCancel = playback::saveMiniEdge,
                    ) { change, amount ->
                        change.consume()
                        val now = limit(playback.miniEdge)
                        val (nowWidth, nowHeight) = PlaybackMath.miniSize(aspect, now)
                        playback.miniEdge = limit(
                            PlaybackMath.pulledEdge(
                                edge = now,
                                width = nowWidth,
                                height = nowHeight,
                                outX = amount.x.toDp().value * if (spot.isRight) -1f else 1f,
                                outY = -amount.y.toDp().value,
                            ),
                        )
                    }
                },
            )
        }
    }
}

/** One finger moves, two resize as well. Leaves taps and the corner's own drag alone. */
private suspend fun PointerInputScope.detectMoveAndPinch(
    onMove: (Offset) -> Unit,
    onZoom: (Float) -> Unit,
    onEnd: () -> Unit,
) = awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false)
    var isPast = false
    var moved = Offset.Zero
    var zoomed = 1f
    try {
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.any { it.isConsumed } || event.changes.none { it.pressed }) break
            val pan = event.calculatePan()
            val zoom = event.calculateZoom()
            if (!isPast) {
                moved += pan
                zoomed *= zoom
                val spread = abs(1f - zoomed) * event.calculateCentroidSize()
                isPast = max(moved.getDistance(), spread) > viewConfiguration.touchSlop
            }
            if (isPast) {
                if (zoom != 1f) onZoom(zoom)
                if (pan != Offset.Zero) onMove(pan)
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        }
    } finally {
        if (isPast) onEnd()
    }
}

/** A small video with its buttons: 10 seconds each way, or held, the previous or next video. */
@Composable
internal fun BoxScope.MiniVideoContent(
    aspect: Float,
    /** Long edge in dp. */
    edge: Float,
    /** On the right side of the screen, so its free corner is the left one. */
    isRight: Boolean,
    playback: PlaybackViewModel,
    holdsVideo: () -> Boolean,
    onClose: () -> Unit,
    onNextSize: () -> Unit,
    /** Makes the resize button something to pull. */
    grip: Modifier = Modifier,
) {
    val (width, height) = PlaybackMath.miniSize(aspect, edge)
    val larger = (edge / PlaybackMath.MINI_EDGE).coerceIn(1f, 1.4f)
    // A tiny one only has room to play and pause.
    val hasSkips = width >= 112f && height >= 108f
    AndroidView(
        factory = ::TextureView,
        update = {
            playback.returns
            if (holdsVideo()) playback.surface.attach(it)
        },
        onRelease = { playback.surface.detach(it) },
        modifier = Modifier
            .align(Alignment.Center)
            .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < width / height),
    )
    Row(
        modifier = Modifier.align(Alignment.Center),
        // A narrow window has just enough room for the three.
        horizontalArrangement = Arrangement.spacedBy(if (width < 140f) 2.dp else 12.dp * larger),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasSkips) {
            PillIconButton(
                icon = loupeIcon(R.drawable.ic_back10),
                contentDescription = "Back 10 seconds",
                onClick = { playback.skip(-PlaybackMath.SKIP_MS) },
                size = 32.dp * larger,
                fill = MiniButtonFill,
                onLongClick = { playback.step(-1) }.takeIf { playback.hasPrevious },
                onLongClickLabel = "Previous video",
            )
        }
        PillIconButton(
            icon = loupeIcon(
                if (playback.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
            ),
            contentDescription = if (playback.isPlaying) "Pause" else "Play",
            onClick = playback::togglePlay,
            size = 36.dp * larger,
            iconSize = 18.dp * larger,
            fill = MiniButtonFill,
        )
        if (hasSkips) {
            PillIconButton(
                icon = loupeIcon(R.drawable.ic_forward10),
                contentDescription = "Forward 10 seconds",
                onClick = { playback.skip(PlaybackMath.SKIP_MS) },
                size = 32.dp * larger,
                fill = MiniButtonFill,
                onLongClick = { playback.step(1) }.takeIf { playback.hasNext },
                onLongClickLabel = "Next video",
            )
        }
    }
    PillIconButton(
        icon = loupeIcon(R.drawable.ic_close),
        contentDescription = "Close miniplayer",
        onClick = onClose,
        modifier = Modifier
            .align(if (isRight) Alignment.TopEnd else Alignment.TopStart)
            .padding(6.dp),
        size = 32.dp,
        iconSize = 16.dp,
        fill = MiniButtonFill,
    )
    PillIconButton(
        icon = loupeIcon(R.drawable.ic_resize),
        contentDescription = "Resize miniplayer",
        onClick = onNextSize,
        modifier = Modifier
            .align(if (isRight) Alignment.TopStart else Alignment.TopEnd)
            .padding(6.dp)
            // Before the mirroring, which would turn the finger's way around too.
            .then(grip)
            // The arrows point out of the corner it is in.
            .graphicsLayer { scaleX = if (isRight) 1f else -1f },
        size = 32.dp,
        iconSize = 16.dp,
        fill = MiniButtonFill,
    )
    MiniProgress(playback, Modifier.align(Alignment.BottomStart))
}

@Composable
private fun MiniProgress(playback: PlaybackViewModel, modifier: Modifier = Modifier) {
    var fraction by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            val duration = playback.player.duration
            fraction = if (duration > 0) {
                (playback.player.currentPosition.toFloat() / duration).coerceIn(0f, 1f)
            } else {
                0f
            }
            delay(250)
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth(fraction)
            .height(3.dp)
            .background(Color.White),
    )
}
