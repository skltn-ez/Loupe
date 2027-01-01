package com.sira.loupe.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.pillInk
import com.sira.loupe.ui.player.PlaybackMath
import com.sira.loupe.ui.theme.LoupeType
import kotlin.math.roundToInt

/** Center row: back 10 s, play/pause, forward 10 s. Holding the outer two changes the video. */
@Composable
fun PlayControls(
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onSkip: (deltaMs: Long) -> Unit,
    /** Null where there is no such video. */
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_back10_line),
            contentDescription = "Back 10 seconds",
            onClick = { onSkip(-PlaybackMath.SKIP_MS) },
            size = 56.dp,
            iconSize = 30.dp,
            onLongClick = onPrevious,
            onLongClickLabel = "Previous video",
        )
        PillIconButton(
            icon = loupeIcon(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
            contentDescription = if (isPlaying) "Pause" else "Play",
            onClick = onTogglePlay,
            size = 72.dp,
            iconSize = 44.dp,
        )
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_forward10_line),
            contentDescription = "Forward 10 seconds",
            onClick = { onSkip(PlaybackMath.SKIP_MS) },
            size = 56.dp,
            iconSize = 30.dp,
            onLongClick = onNext,
            onLongClickLabel = "Next video",
        )
    }
}

/**
 * Track with a knob, and under it the time and length. Dragging seeks; [onScrubStart]/[onScrubEnd]
 * bracket the gesture so the host can pause auto-hide.
 */
@Composable
fun Scrubber(
    position: () -> Long,
    duration: () -> Long,
    onScrubStart: () -> Unit,
    onScrub: (fraction: Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val positionMs = position()
    val durationMs = duration()
    Column(modifier = modifier) {
        ScrubberTrack(
            positionMs = positionMs,
            durationMs = durationMs,
            onScrubStart = onScrubStart,
            onScrub = onScrub,
            onScrubEnd = onScrubEnd,
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            for (ms in listOf(positionMs, durationMs)) {
                Text(
                    text = MediaGrouper.formatDuration(ms),
                    style = LoupeType.tile,
                    color = pillInk(),
                )
            }
        }
    }
}

/** Darkens a video, most at the top and bottom, so that white controls show on bright pictures. */
fun Modifier.videoDim(amount: () -> Float): Modifier = drawBehind {
    val alpha = amount()
    if (alpha <= 0f) return@drawBehind
    drawRect(Color.Black, alpha = 0.26f * alpha)
    val top = 170.dp.toPx().coerceAtMost(size.height / 2)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.62f),
            0.55f to Color.Black.copy(alpha = 0.34f),
            1f to Color.Transparent,
            endY = top,
        ),
        size = Size(size.width, top),
        alpha = alpha,
    )
    val bottom = 330.dp.toPx().coerceAtMost(size.height * 0.6f)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.55f to Color.Black.copy(alpha = 0.68f),
            1f to Color.Black.copy(alpha = 0.9f),
            startY = size.height - bottom,
            endY = size.height,
        ),
        topLeft = Offset(0f, size.height - bottom),
        size = Size(size.width, bottom),
        alpha = alpha,
    )
}

@Composable
private fun ScrubberTrack(
    positionMs: Long,
    durationMs: Long,
    onScrubStart: () -> Unit,
    onScrub: (fraction: Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var scrubFraction by remember { mutableFloatStateOf(-1f) }
    val liveFraction = if (durationMs > 0) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val fraction = if (scrubFraction >= 0f) scrubFraction else liveFraction

    fun fractionAt(x: Float, width: Int): Float =
        if (width > 0) (x / width).coerceIn(0f, 1f) else 0f

    val ink = pillInk()
    BoxWithConstraints(modifier = modifier) {
        val widthPx = constraints.maxWidth

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(ink.copy(alpha = 0.34f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(3.dp)
                    .background(ink),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    val knobRadius = 6.dp.toPx()
                    IntOffset(
                        x = (fraction * widthPx - knobRadius).roundToInt()
                            .coerceIn(0, (widthPx - knobRadius * 2).roundToInt().coerceAtLeast(0)),
                        y = 0,
                    )
                }
                .size(12.dp)
                .clip(CircleShape)
                .background(ink),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(durationMs) {
                    if (durationMs <= 0) return@pointerInput
                    detectTapGestures { offset: Offset ->
                        onScrub(fractionAt(offset.x, size.width))
                    }
                }
                .pointerInput(durationMs) {
                    if (durationMs <= 0) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            onScrubStart()
                            val f = fractionAt(startOffset.x, size.width)
                            scrubFraction = f
                            onScrub(f)
                        },
                        onHorizontalDrag = { change, _ ->
                            val f = fractionAt(change.position.x, size.width)
                            scrubFraction = f
                            onScrub(f)
                        },
                        onDragEnd = {
                            scrubFraction = -1f
                            onScrubEnd()
                        },
                        onDragCancel = {
                            scrubFraction = -1f
                            onScrubEnd()
                        },
                    )
                },
        )
    }
}
