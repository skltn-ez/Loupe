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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.player.PlaybackMath
import com.sira.loupe.ui.theme.Accent
import kotlin.math.roundToInt

private val ScrubberBg = Color(0x8C000000) // rgba(0,0,0,0.55)
private val TrackColor = Color(0xFF555555)
private val KnobColor = Color.White
private val TotalTimeColor = Color(0xFFC8C8C8)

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
            containerColor = ScrubberBg,
        )
        PillIconButton(
            icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            onClick = onTogglePlay,
            size = 72.dp,
            containerColor = ScrubberBg,
        )
        PillIconButton(
            icon = Icons.Filled.Forward10,
            contentDescription = "Forward 10 seconds",
            onClick = { onSkip(PlaybackMath.SKIP_MS) },
            size = 52.dp,
            containerColor = ScrubberBg,
        )
    }
}

/** Shows the playback speed and steps to the next one; accent when not 1x. */
@Composable
fun SpeedPill(speed: Float, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interactionSource)
            .height(44.dp)
            .widthIn(min = 44.dp)
            .clip(RoundedCornerShape(50))
            .background(ScrubberBg)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClickLabel = "Change speed",
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = PlaybackMath.speedLabel(speed),
            color = if (speed == 1f) Color.White else Accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Bottom scrubber pill: current time, accent progress with white knob,
 * total time and loop icon. Dragging seeks; [onScrubStart]/[onScrubEnd]
 * bracket the gesture so the host can pause auto-hide.
 */
@Composable
fun ScrubberPill(
    positionMs: Long,
    durationMs: Long,
    onScrubStart: () -> Unit,
    onScrub: (fraction: Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(ScrubberBg)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = MediaGrouper.formatDuration(positionMs),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
        Spacer(modifier = Modifier.width(10.dp))
        ScrubberTrack(
            positionMs = positionMs,
            durationMs = durationMs,
            onScrubStart = onScrubStart,
            onScrub = onScrub,
            onScrubEnd = onScrubEnd,
            modifier = Modifier
                .weight(1f)
                .height(28.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = MediaGrouper.formatDuration(durationMs),
            fontSize = 12.sp,
            color = TotalTimeColor,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Filled.Loop,
            contentDescription = "Looping",
            tint = Accent,
            modifier = Modifier.size(16.dp),
        )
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
                    .background(Accent),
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
