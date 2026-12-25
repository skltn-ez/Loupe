package com.sira.loupe.ui.player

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.viewinterop.AndroidView
import com.sira.loupe.R
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.loupeIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val MiniShape = RoundedCornerShape(16.dp)

/** The video under it moves all the time, so its buttons go without the blur. */
private val MiniButtonFill = Color.White.copy(alpha = 0.6f)
private val LongEdge = 208.dp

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
            val aspect = remember(video) {
                val size = playback.displaySize(video.item)
                when {
                    size != null -> size.width / size.height
                    video.item.width > 0 && video.item.height > 0 ->
                        video.item.width.toFloat() / video.item.height
                    else -> 16f / 9f
                }
            }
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
            AndroidView(
                factory = { context ->
                    TextureView(context).also { playback.surface.attach(it) }
                },
                onRelease = { playback.surface.detach(it) },
                modifier = Modifier
                    .align(Alignment.Center)
                    .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < width / height),
            )
            PillIconButton(
                icon = loupeIcon(if (playback.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                contentDescription = if (playback.isPlaying) "Pause" else "Play",
                onClick = playback::togglePlay,
                modifier = Modifier.align(Alignment.Center),
                fill = MiniButtonFill,
            )
            PillIconButton(
                icon = loupeIcon(R.drawable.ic_close),
                contentDescription = "Close miniplayer",
                onClick = playback::closeMini,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                size = 32.dp,
                iconSize = 16.dp,
                fill = MiniButtonFill,
            )
            MiniProgress(playback, Modifier.align(Alignment.BottomStart))
        }
    }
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
