package com.sira.loupe.ui.viewer.text

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sira.loupe.data.PhotoCode
import com.sira.loupe.data.Spot
import com.sira.loupe.data.WifiLogin
import com.sira.loupe.ui.components.LocalPlate
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.frosted
import com.sira.loupe.ui.components.pillInk
import com.sira.loupe.ui.theme.GlassInk
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion
import kotlin.math.roundToInt

/** Marks the chosen words or QR code on the photo, with what can be done with them beside it. */
@Composable
fun ReaderLayer(
    state: ReaderState,
    onCopy: (text: String, isSecret: Boolean) -> Unit,
    onShare: (String) -> Unit,
    onOpen: (link: String) -> Unit,
    onJoin: (WifiLogin) -> Unit,
) {
    val color = LocalSkin.current.accent
    Canvas(Modifier.fillMaxSize()) {
        val outlines = state.shapes.map { shape ->
            Path().apply {
                shape.corners.forEachIndexed { i, corner ->
                    val at = state.toPage(corner) ?: return@Canvas
                    if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
                }
                close()
            }
        }
        if (state.code != null) {
            val line = Stroke(3.dp.toPx(), join = StrokeJoin.Round)
            outlines.forEach { drawPath(it, color, style = line) }
            return@Canvas
        }
        outlines.forEach { drawPath(it, color, alpha = 0.4f) }
        val words = state.text?.words ?: return@Canvas
        val range = state.selection ?: return@Canvas
        val first = words[range.first].quad
        val last = words[range.last].quad
        drawHandle(state, first.topLeft, first.bottomLeft, color)
        drawHandle(state, last.topRight, last.bottomRight, color)
    }

    Beside(state, visible = state.selection != null && !state.isDragging) {
        Row(
            modifier = Modifier
                .frosted(PillShape)
                .pointerInput(Unit) { detectTapGestures {} }
                .padding(horizontal = 4.dp),
        ) {
            MenuButton("Copy") { onCopy(state.selectedText, false) }
            MenuButton("Share") { onShare(state.selectedText) }
            if (!state.hasAll) MenuButton("Select all", state::selectAll)
        }
    }

    var last by remember { mutableStateOf(state.code) }
    state.code?.let { last = it }
    Beside(state, visible = state.code != null) {
        last?.let { CodeCard(it, onCopy, onOpen, onJoin) }
    }
}

@Composable
private fun MenuButton(text: String, onClick: () -> Unit) {
    PillButton(text = text, onClick = onClick, fill = Color.Transparent, ink = pillInk())
}

/** Shows all of what the code says, so that a link can be judged before it is opened. */
@Composable
private fun CodeCard(
    code: PhotoCode,
    onCopy: (String, Boolean) -> Unit,
    onOpen: (String) -> Unit,
    onJoin: (WifiLogin) -> Unit,
) {
    val link = code.link
    val wifi = code.wifi
    val plate = LocalPlate.current
    Column(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .frosted(RoundedCornerShape(26.dp))
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = link ?: wifi?.summary ?: code.text,
            style = LoupeType.group,
            color = pillInk(),
            modifier = Modifier
                .heightIn(max = 160.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (link != null || wifi != null) {
                PillButton(
                    text = if (link != null) "Open" else "Connect",
                    onClick = {
                        if (link != null) onOpen(link) else wifi?.let(onJoin)
                    },
                    fill = plate?.ink ?: Color.White,
                    ink = plate?.onInk ?: GlassInk,
                )
            }
            PillButton(
                text = if (wifi?.password != null) "Copy password" else "Copy",
                onClick = { onCopy(link ?: wifi?.password ?: wifi?.name ?: code.text, wifi?.password != null) },
                fill = pillInk().copy(alpha = 0.12f),
                ink = pillInk(),
            )
        }
    }
}

/** A line along the word's edge with a knob below it, tilted as the word is. */
private fun DrawScope.drawHandle(state: ReaderState, top: Spot, bottom: Spot, color: Color) {
    val from = state.toPage(top) ?: return
    val to = state.toPage(bottom) ?: return
    val length = (to - from).getDistance()
    val down = if (length > 0f) (to - from) / length else Offset(0f, 1f)
    val radius = KnobRadius.toPx()
    drawLine(color, from, to + down * radius, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(Color.White, radius + 1.5.dp.toPx(), to + down * radius)
    drawCircle(color, radius, to + down * radius)
}

/** Puts [content] above what is chosen, below it where there is no room, and always on screen. */
@Composable
private fun Beside(state: ReaderState, visible: Boolean, content: @Composable () -> Unit) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Stays where it was while it fades out.
    var place by remember { mutableStateOf(Rect.Zero) }
    Box(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(12.dp)
            .onGloballyPositioned { origin = it.positionInRoot() },
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = Motion.fadeEnter,
            exit = Motion.fadeExit,
            modifier = Modifier.layout { measurable, constraints ->
                val menu = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val corners = state.shapes.flatMap { it.corners }.mapNotNull(state::toPage)
                    if (corners.isNotEmpty()) {
                        place = Rect(
                            left = corners.minOf { it.x },
                            top = corners.minOf { it.y },
                            right = corners.maxOf { it.x },
                            bottom = corners.maxOf { it.y },
                        )
                    }
                    val gap = 12.dp.toPx()
                    val above = place.top - origin.y - gap - menu.height
                    val below = place.bottom - origin.y + gap + 2 * KnobRadius.toPx()
                    val room = (constraints.maxHeight - menu.height).coerceAtLeast(0)
                    val y = if (above >= 0f) above else below
                    val x = place.center.x - origin.x - menu.width / 2f
                    menu.place(
                        x = x.roundToInt().coerceIn(0, (constraints.maxWidth - menu.width).coerceAtLeast(0)),
                        y = y.roundToInt().coerceIn(0, room),
                    )
                }
            },
        ) {
            content()
        }
    }
}

private val KnobRadius = 7.dp
