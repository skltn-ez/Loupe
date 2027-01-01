package com.sira.loupe.ui.viewer.crop

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.frosted
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.pillInk
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.viewer.frame.Box4
import com.sira.loupe.ui.viewer.frame.ShapePicker
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** The play and pause of a video behind a crop, and where it is. */
interface CropVideo {
    val isPlaying: Boolean
    fun togglePlay()
    fun pause()
    fun seekTo(ms: Long)
}

/** Crops, turns and straightens a photo, or a video on one of its frames: it moves under a frame, and its corners can be pulled. */
@Composable
fun CropEditor(
    state: CropState,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    /** Null for a photo. */
    video: CropVideo? = null,
) {
    BackHandler(onBack = onCancel)
    LaunchedEffect(state) { state.open() }
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.getTop(density)
    val navigationBar = WindowInsets.navigationBars.getBottom(density)
    // Any change to the crop stops the video, so that it lands on the picture that was touched.
    fun pausing(action: () -> Unit): () -> Unit = {
        video?.pause()
        action()
    }
    val timeline = video.takeIf { state.isTimed }
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val isWide = maxWidth > maxHeight
        val above = TopHeight + (if (isWide) 14.dp else 28.dp)
        val below = 16.dp + ButtonHeight + (if (isWide) 14.dp else 28.dp + DialHeight + 14.dp) +
            (if (timeline != null) TimeRowHeight + (if (isWide) 8.dp else 14.dp) else 0.dp)
        Box(
            Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val width = placeable.width.toFloat()
                    val height = placeable.height.toFloat()
                    val side = 24.dp.toPx()
                    val top = statusBar + above.toPx()
                    state.layout(
                        page = Box4(0f, 0f, width, height),
                        room = Box4(
                            left = side,
                            top = top,
                            width = width - 2 * side,
                            height = (height - top - navigationBar - below.toPx())
                                .coerceAtLeast(1f),
                        ),
                    )
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
                .cropGestures(state, video),
        ) {
            Canvas(Modifier.fillMaxSize()) { drawCrop(state) }
            // Pulling a corner near the screen's edge must not go back.
            for (sideX in Sides) {
                for (sideY in Sides) CornerGuard(state, sideX, sideY)
            }
        }

        val fades = Modifier.graphicsLayer { alpha = state.controls }
        Row(
            modifier = fades
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton("Cancel", pausing(onCancel), height = TopButtonHeight, style = LoupeType.group)
            Spacer(Modifier.weight(1f))
            if (state.hasChanges) {
                PillButton("Reset", pausing(state::reset), height = TopButtonHeight, style = LoupeType.group)
            }
            PillButton(
                text = "Save copy",
                onClick = pausing(onSave),
                fill = Color.White,
                height = TopButtonHeight,
                style = LoupeType.group,
            )
        }

        val controls = fades
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
        if (isWide) {
            Column(controls, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (timeline != null) TimeRow(state, timeline, Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StraightenDial(state, video, Modifier.weight(1f))
                    CropButtons(state, video, Modifier.weight(1f))
                }
            }
        } else {
            Column(controls, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                StraightenDial(state, video, Modifier.fillMaxWidth())
                if (timeline != null) TimeRow(state, timeline, Modifier.fillMaxWidth())
                CropButtons(state, video, Modifier.fillMaxWidth())
            }
        }
    }
}

private val TopButtonHeight = 48.dp
private val TopHeight = 3.dp + TopButtonHeight
private val ButtonHeight = 52.dp
private val DialHeight = 58.dp
private val TimeRowHeight = 48.dp
private val TrackHeight = 44.dp
private val KnobRadius = 6.dp
private val DotRadius = 3.5.dp
private val TrackLine = 3.dp

/** How near a start the track snaps to, in screen distance. */
private val SnapReach = 8.dp

/** A corner can be caught this far from its point. */
private val CornerReach = 28.dp
private val MinFrame = 60.dp
private val Sides = listOf(-1, 1)

@Composable
private fun CropButtons(state: CropState, video: CropVideo?, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_turn),
            contentDescription = "Turn left",
            onClick = { video?.pause(); state.turnLeft() },
            size = ButtonHeight,
            iconSize = 23.dp,
        )
        ShapePicker(
            shapes = CropShape.entries,
            selected = state.shape,
            label = CropShape::label,
            room = { if (it == CropShape.Original) 1.6f else 1f },
            onSelect = { video?.pause(); state.choose(it) },
            modifier = Modifier.weight(1f),
        )
    }
}

/** The video's play and pause, its track with a crop start at each dot, and a button to add or remove an area. */
@Composable
private fun TimeRow(state: CropState, video: CropVideo, modifier: Modifier = Modifier) {
    val canRemove = state.isOnStart && state.timeMs > 0
    val canAdd = state.canAddArea
    val enabled = canRemove || canAdd
    Row(
        modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .height(TimeRowHeight)
                .frosted(PillShape)
                .padding(start = 2.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val playing = video.isPlaying
            Box(
                Modifier
                    .size(44.dp)
                    .clip(PillShape)
                    .clickable(role = Role.Button, onClick = video::togglePlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = loupeIcon(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = pillInk(),
                    modifier = Modifier.size(20.dp),
                )
            }
            CropTrack(state, video, Modifier.weight(1f).height(TrackHeight))
            Text(
                text = MediaGrouper.formatDuration(state.timeMs),
                style = LoupeType.tile,
                color = pillInk(),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        PillIconButton(
            icon = loupeIcon(if (canRemove) R.drawable.ic_minus else R.drawable.ic_plus),
            contentDescription = if (canRemove) "Remove this crop change" else "Change the crop from here",
            onClick = {
                when {
                    canRemove -> { video.pause(); state.removeArea() }
                    canAdd -> { video.pause(); state.addArea() }
                }
            },
            size = TimeRowHeight,
            modifier = Modifier
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
                .semantics { if (!enabled) disabled() },
        )
    }
}

/** A line of the video's length with a knob at the time and a dot at each crop start. Tap or drag to seek. */
@Composable
private fun CropTrack(state: CropState, video: CropVideo, modifier: Modifier = Modifier) {
    val ink = pillInk()
    val duration = state.durationMs.toFloat()
    val fraction = (state.timeMs / duration).coerceIn(0f, 1f)
    val starts = state.startsMs
    val index = state.activeIndex
    val reachPx = with(LocalDensity.current) { SnapReach.toPx() }
    val knobPx = with(LocalDensity.current) { KnobRadius.toPx() }
    var trackWidth by remember { mutableIntStateOf(0) }

    /** The line is a knob's radius shorter at each end. */
    fun shareAt(x: Float): Float = (x - knobPx) / (trackWidth - 2 * knobPx).coerceAtLeast(1f)

    fun scrubTo(share: Float) {
        if (trackWidth <= 0) return
        val reach = (reachPx / trackWidth * state.durationMs).roundToLong()
        val wanted = (share.coerceIn(0f, 1f) * state.durationMs).roundToLong()
        val snapped = CropTimes.snap(state.startsMs, wanted, reach)
        video.pause()
        state.seek(snapped)
        video.seekTo(snapped)
    }

    Box(
        modifier
            .onSizeChanged { trackWidth = it.width }
            .pointerInput(state, video) {
                detectTapGestures { offset -> scrubTo(shareAt(offset.x)) }
            }
            .pointerInput(state, video) {
                detectHorizontalDragGestures(
                    onDragStart = { offset -> scrubTo(shareAt(offset.x)) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        scrubTo(shareAt(change.position.x))
                    },
                )
            }
            .semantics {
                contentDescription = "Position"
                stateDescription = "${MediaGrouper.formatDuration(state.timeMs)}, crop ${index + 1} of ${starts.size}"
                progressBarRangeInfo = ProgressBarRangeInfo(current = fraction, range = 0f..1f, steps = 0)
                setProgress { share -> scrubTo(share); true }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val knob = KnobRadius.toPx()
            val line = TrackLine.toPx()
            val middle = size.height / 2
            val left = knob
            val span = size.width - 2 * knob
            val x = left + span * fraction
            drawLine(ink.copy(alpha = 0.25f), Offset(left, middle), Offset(left + span, middle), line, StrokeCap.Round)
            drawLine(ink, Offset(left, middle), Offset(x, middle), line, StrokeCap.Round)
            if (starts.size > 1) {
                for (start in starts) {
                    drawCircle(ink, DotRadius.toPx(), Offset(left + span * start / duration, middle))
                }
            }
            drawCircle(ink, knob, Offset(x, middle))
        }
    }
}

@Composable
private fun CornerGuard(state: CropState, sideX: Int, sideY: Int) {
    Box(
        Modifier
            .offset {
                val frame = state.pose?.frame ?: return@offset IntOffset.Zero
                val half = CornerReach.toPx()
                IntOffset(
                    (frame.centerX + sideX * frame.width / 2 - half).roundToInt(),
                    (frame.centerY + sideY * frame.height / 2 - half).roundToInt(),
                )
            }
            .size(CornerReach * 2)
            .systemGestureExclusion(),
    )
}

/** One finger drags the photo or a corner of the frame, two zoom. */
private fun Modifier.cropGestures(state: CropState, video: CropVideo?): Modifier = pointerInput(state, video) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        if (!state.grab()) return@awaitEachGesture
        video?.pause()
        val start = state.pose ?: return@awaitEachGesture
        val corner = cornerAt(start.frame, down.position, CornerReach.toPx())
        try {
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.none { it.pressed }) break
                if (corner != null) {
                    val finger = event.changes.firstOrNull { it.id == down.id && it.pressed } ?: break
                    val moved = finger.position - down.position
                    state.pullCorner(
                        start, corner.first, corner.second, moved.x, moved.y, MinFrame.toPx(),
                    )
                } else {
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) state.zoom(zoom)
                    val pan = event.calculatePan()
                    if (pan != Offset.Zero) state.pan(pan.x, pan.y)
                }
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        } finally {
            state.letGo()
        }
    }
}

/** The nearest corner within [reach] of [position], as -1 or 1 for each direction. */
private fun cornerAt(frame: Box4, position: Offset, reach: Float): Pair<Int, Int>? {
    val sideX = if (position.x < frame.centerX) -1 else 1
    val sideY = if (position.y < frame.centerY) -1 else 1
    val distance = hypot(
        position.x - (frame.centerX + sideX * frame.width / 2),
        position.y - (frame.centerY + sideY * frame.height / 2),
    )
    return if (distance <= reach) sideX to sideY else null
}

private fun DrawScope.drawCrop(state: CropState) {
    val pose = state.pose ?: return
    withTransform({
        translate(pose.screenX, pose.screenY)
        rotate(pose.angle, Offset.Zero)
        scale(pose.scale, pose.scale, Offset.Zero)
        translate(-state.photoWidth / 2 - pose.x, -state.photoHeight / 2 - pose.y)
    }) {
        drawImage(
            image = state.picture,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(state.photoWidth.toInt(), state.photoHeight.toInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
    val controls = state.controls
    if (controls == 0f) return
    val frame = pose.frame
    val left = frame.left
    val top = frame.top
    val right = left + frame.width
    val bottom = top + frame.height
    clipRect(left, top, right, bottom, ClipOp.Difference) {
        drawRect(Color.Black, alpha = 0.66f * controls)
    }
    val line = 1.dp.toPx()
    val grid = state.grid * 0.55f * controls
    if (grid > 0f) {
        for (third in 1..2) {
            val x = left + frame.width * third / 3
            val y = top + frame.height * third / 3
            drawLine(Color.White, Offset(x, top), Offset(x, bottom), line, alpha = grid)
            drawLine(Color.White, Offset(left, y), Offset(right, y), line, alpha = grid)
        }
    }
    drawRect(
        color = Color.White,
        topLeft = Offset(left - line / 2, top - line / 2),
        size = Size(frame.width + line, frame.height + line),
        alpha = controls,
        style = Stroke(line),
    )
    // Thick corners just outside the frame.
    val thick = 3.dp.toPx()
    val arm = 20.dp.toPx()
    for (sideX in Sides) {
        for (sideY in Sides) {
            val x = if (sideX < 0) left - thick else right
            val y = if (sideY < 0) top - thick else bottom
            val armX = if (sideX < 0) x else x + thick - arm
            val armY = if (sideY < 0) y else y + thick - arm
            drawRect(Color.White, Offset(armX, y), Size(arm, thick), alpha = controls)
            drawRect(Color.White, Offset(x, armY), Size(thick, arm), alpha = controls)
        }
    }
}

/** A ruler that turns the photo a little, up to 45 degrees each way. */
@Composable
private fun StraightenDial(state: CropState, video: CropVideo?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(DialHeight)
            .pointerInput(state, video) {
                val step = DegreeWidth.toPx()
                var from = 0f
                var moved = 0f
                fun settle() {
                    state.straighten(state.tilt.roundToInt().toFloat())
                    state.letGo()
                }
                detectHorizontalDragGestures(
                    onDragStart = {
                        state.grab()
                        video?.pause()
                        from = state.tilt
                        moved = 0f
                    },
                    onDragEnd = ::settle,
                    onDragCancel = ::settle,
                ) { change, amount ->
                    change.consume()
                    moved += amount
                    state.straighten(from - moved / step)
                }
            }
            .semantics {
                contentDescription = "Straighten"
                stateDescription = "${state.degrees} degrees"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = state.tilt,
                    range = -CropMath.MAX_TILT..CropMath.MAX_TILT,
                    steps = 2 * CropMath.MAX_TILT.toInt() - 1,
                )
                setProgress { state.straighten(it); true }
            },
    ) {
        Text(
            text = "${state.degrees}°",
            style = LoupeType.group,
            color = Color.White,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        Canvas(Modifier.fillMaxSize()) {
            val step = DegreeWidth.toPx()
            val middle = size.width / 2
            val visible = middle.coerceAtMost(170.dp.toPx())
            val first = ceil(state.tilt - visible / step).toInt().coerceAtLeast(-45)
            val last = floor(state.tilt + visible / step).toInt().coerceAtMost(45)
            val base = 48.dp.toPx()
            for (degree in first..last) {
                val away = (degree - state.tilt) * step
                val tall = degree % 5 == 0
                val fade = (1.4f * (1f - abs(away) / visible)).coerceIn(0f, 1f)
                val tick = (if (tall) 14.dp else 8.dp).toPx()
                drawLine(
                    color = Color.White,
                    start = Offset(middle + away, base - tick),
                    end = Offset(middle + away, base),
                    strokeWidth = 1.5.dp.toPx(),
                    alpha = fade * (if (tall) 0.9f else 0.45f),
                )
            }
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(middle - 1.25.dp.toPx(), 26.dp.toPx()),
                size = Size(2.5.dp.toPx(), 26.dp.toPx()),
                cornerRadius = CornerRadius(1.25.dp.toPx()),
            )
        }
    }
}

private val DegreeWidth = 7.dp
