package com.sira.loupe.ui.player

import android.graphics.Rect
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.viewinterop.AndroidView
import com.sira.loupe.R
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.loupeIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val MiniShape = RoundedCornerShape(16.dp)

/** The video under it moves all the time, so its buttons go without the blur. */
private val MiniButtonFill = Color.White.copy(alpha = 0.6f)
internal val LongEdge = 208.dp

/** Keeps the miniplayer clear of the nav bar, the back-to-top button and the viewer's bar. */
private val BottomClearance = 122.dp

/**
 * Floating video over the rest of the app. Drag to move it (it settles on the
 * nearest side), tap to return to the viewer.
 */
@Composable
fun MiniPlayer(
    playback: PlaybackViewModel,
    onExpand: (MiniVideo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val origin = TransformOrigin(1f, 0.85f)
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
                onExpand = { if (playback.mini == video) onExpand(video) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiniPlayerBox(
    aspect: Float,
    playback: PlaybackViewModel,
    onExpand: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
            .padding(12.dp),
    ) {
        val (width, height) = PlaybackMath.miniSize(aspect, LongEdge.value)
        val bounds = with(LocalDensity.current) {
            Offset(
                x = (constraints.maxWidth - width.dp.toPx()).coerceAtLeast(0f),
                y = (constraints.maxHeight - height.dp.toPx() - BottomClearance.toPx())
                    .coerceAtLeast(0f),
            )
        }
        val position = remember(bounds) { Animatable(bounds, Offset.VectorConverter) }

        Box(
            modifier = Modifier
                .offset { position.value.round() }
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
                .pointerInput(position) {
                    fun settle() {
                        scope.launch {
                            position.animateTo(
                                Offset(
                                    PlaybackMath.snapX(position.value.x, bounds.x),
                                    position.value.y,
                                ),
                                spring(
                                    dampingRatio = 0.8f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    }
                    detectDragGestures(
                        onDragEnd = ::settle,
                        onDragCancel = ::settle,
                    ) { change, amount ->
                        change.consume()
                        scope.launch {
                            val next = position.value + amount
                            position.snapTo(
                                Offset(
                                    next.x.coerceIn(0f, bounds.x),
                                    next.y.coerceIn(0f, bounds.y),
                                ),
                            )
                        }
                    }
                }
                .clickable(onClickLabel = "Open video", onClick = onExpand),
        ) {
            MiniVideoContent(
                aspect = aspect,
                playback = playback,
                // Over other apps, the video is shown elsewhere.
                holdsVideo = { !playback.isFloating && !playback.isInWindow },
                onClose = playback::closeMini,
            )
        }
    }
}

/** A small video with its buttons: 10 seconds each way, or held, the previous or next video. */
@Composable
internal fun BoxScope.MiniVideoContent(
    aspect: Float,
    playback: PlaybackViewModel,
    holdsVideo: () -> Boolean,
    onClose: () -> Unit,
) {
    val (width, height) = PlaybackMath.miniSize(aspect, LongEdge.value)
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
        horizontalArrangement = Arrangement.spacedBy(if (width < 140f) 2.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_back10),
            contentDescription = "Back 10 seconds",
            onClick = { playback.skip(-PlaybackMath.SKIP_MS) },
            size = 32.dp,
            fill = MiniButtonFill,
            onLongClick = { playback.step(-1) }.takeIf { playback.hasPrevious },
            onLongClickLabel = "Previous video",
        )
        PillIconButton(
            icon = loupeIcon(
                if (playback.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
            ),
            contentDescription = if (playback.isPlaying) "Pause" else "Play",
            onClick = playback::togglePlay,
            size = 36.dp,
            iconSize = 18.dp,
            fill = MiniButtonFill,
        )
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_forward10),
            contentDescription = "Forward 10 seconds",
            onClick = { playback.skip(PlaybackMath.SKIP_MS) },
            size = 32.dp,
            fill = MiniButtonFill,
            onLongClick = { playback.step(1) }.takeIf { playback.hasNext },
            onLongClickLabel = "Next video",
        )
    }
    PillIconButton(
        icon = loupeIcon(R.drawable.ic_close),
        contentDescription = "Close miniplayer",
        onClick = onClose,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(6.dp),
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
