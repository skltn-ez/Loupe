package com.sira.loupe.ui.viewer

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.frosted
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.player.PlaybackMath
import com.sira.loupe.ui.theme.GlassInk
import com.sira.loupe.ui.theme.LoupeType
import kotlin.math.roundToInt

private val TrackColor = Color.Black.copy(alpha = 0.25f)
private val KnobColor = Color.White

/** Center row: back 10 s, play/pause, forward 10 s. */
@Composable
fun PlayControls(
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onSkip: (deltaMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillIconButton(
            icon = Icons.Filled.Replay10,
            contentDescription = "Back 10 seconds",
            onClick = { onSkip(-PlaybackMath.SKIP_MS) },
            size = 52.dp,
        )
        PillIconButton(
            icon = loupeIcon(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
            contentDescription = if (isPlaying) "Pause" else "Play",
            onClick = onTogglePlay,
            size = 72.dp,
        )
        PillIconButton(
            icon = Icons.Filled.Forward10,
            contentDescription = "Forward 10 seconds",
            onClick = { onSkip(PlaybackMath.SKIP_MS) },
            size = 52.dp,
        )
    }
}

/** Shows the playback speed and steps to the next one; solid when not 1x. */
@Composable
fun SpeedButton(speed: Float, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interactionSource)
            .size(48.dp)
            .frosted(CircleShape, fill = if (speed == 1f) null else Color.White)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClickLabel = "Change speed",
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = PlaybackMath.speedLabel(speed),
            style = LoupeType.pill,
            color = GlassInk,
        )
    }
}

/**
 * Time, track with a white knob, length and, while [looping], the loop icon. Dragging
 * seeks; [onScrubStart]/[onScrubEnd] bracket the gesture so the host can pause auto-hide.
 */
@Composable
fun ScrubberPill(
    position: () -> Long,
    duration: () -> Long,
    looping: Boolean,
    onScrubStart: () -> Unit,
    onScrub: (fraction: Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val positionMs = position()
    val durationMs = duration()
    Row(
        modifier = modifier
            .height(48.dp)
            .frosted(PillShape)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = MediaGrouper.formatDuration(positionMs),
            style = LoupeType.tile,
            color = GlassInk,
        )
        ScrubberTrack(
            positionMs = positionMs,
            durationMs = durationMs,
            onScrubStart = onScrubStart,
            onScrub = onScrub,
            onScrubEnd = onScrubEnd,
            modifier = Modifier
                .weight(1f)
                .height(44.dp),
        )
        Text(
            text = MediaGrouper.formatDuration(durationMs),
            style = LoupeType.tile,
            color = GlassInk,
        )
        if (looping) {
            Icon(
                imageVector = loupeIcon(R.drawable.ic_loop),
                contentDescription = "Looping",
                tint = GlassInk,
                modifier = Modifier.size(16.dp),
            )
        }
    }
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

    BoxWithConstraints(modifier = modifier) {
        val widthPx = constraints.maxWidth

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(TrackColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(4.dp)
                    .background(GlassInk),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    val knobRadius = 8.dp.toPx()
                    IntOffset(
                        x = (fraction * widthPx - knobRadius).roundToInt()
                            .coerceIn(0, (widthPx - knobRadius * 2).roundToInt().coerceAtLeast(0)),
                        y = 0,
                    )
                }
                .size(16.dp)
                .clip(CircleShape)
                .background(KnobColor),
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
