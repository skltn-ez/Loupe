package com.sira.loupe.ui.viewer.frame

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.FrameShape
import com.sira.loupe.ui.components.IconRow
import com.sira.loupe.ui.components.LocalPlate
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.frosted
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.pillInk
import com.sira.loupe.ui.theme.GlassInk
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion

/** Sets the frame of a video: drag and pinch, a shape, then lock it. */
@Composable
fun FrameEditor(
    state: VideoFrameState,
    onCancel: () -> Unit,
    onLock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(state) {
                detectTransformGestures { _, pan, zoom, _ -> state.drag(pan, zoom) }
            },
    ) {
        val isWide = maxWidth > maxHeight
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = if (isWide) 6.dp else 16.dp),
        ) {
            Text(
                text = "Set the frame",
                style = LoupeType.sheetTitle,
                color = Color.White,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Drag to move, pinch to zoom.",
                style = LoupeType.count,
                color = HintColor,
            )
        }
        val controls = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        val shapes: @Composable (Modifier) -> Unit = { shapesModifier ->
            ShapePicker(
                shapes = FrameShape.entries,
                selected = state.draft?.shape,
                label = FrameShape::label,
                // The two names need more room than the numbers.
                room = { if (it.aspect == null) 1.5f else 1f },
                onSelect = { state.setShape(scope, it) },
                modifier = shapesModifier,
            )
        }
        val buttons: @Composable (Modifier) -> Unit = { buttonsModifier ->
            Row(buttonsModifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    text = "Cancel",
                    onClick = onCancel,
                    fill = CancelColor,
                    ink = Color.White,
                    height = 52.dp,
                    style = LoupeType.button,
                    modifier = Modifier.weight(1f),
                )
                PillButton(
                    text = "Lock frame",
                    onClick = onLock,
                    icon = loupeIcon(R.drawable.ic_lock),
                    fill = Color.White,
                    height = 52.dp,
                    style = LoupeType.button,
                    modifier = Modifier.weight(1.35f),
                )
            }
        }
        if (isWide) {
            Row(controls, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shapes(Modifier.weight(1f))
                buttons(Modifier.weight(1f))
            }
        } else {
            Column(controls, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                shapes(Modifier.fillMaxWidth())
                buttons(Modifier.fillMaxWidth())
            }
        }
    }
}

private val HintColor = Color(0xFFD0D0D3)
private val CancelColor = Color(0xFF29292C)

/** One of [shapes], each as wide as its share of [room]. */
@Composable
internal fun <T> ShapePicker(
    shapes: List<T>,
    selected: T?,
    label: (T) -> String,
    room: (T) -> Float,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val solid = LocalPlate.current?.ink ?: Color.White
    val onSolid = LocalPlate.current?.onInk ?: GlassInk
    Row(
        modifier = modifier
            .frosted(PillShape)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        shapes.forEach { shape ->
            val fill by animateColorAsState(
                if (shape == selected) solid else solid.copy(alpha = 0f),
                label = "shapeFill",
            )
            Box(
                modifier = Modifier
                    .weight(room(shape))
                    .height(44.dp)
                    .clip(PillShape)
                    .background(fill)
                    .selectable(
                        selected = shape == selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(shape) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(shape),
                    style = LoupeType.group,
                    color = if (shape == selected) onSolid else pillInk(),
                    maxLines = 1,
                )
            }
        }
    }
}

/** What can be done with a locked frame; drops down from the Locked pill. */
@Composable
fun LockMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    onShowWhole: () -> Unit,
    onChange: () -> Unit,
    onUnlock: () -> Unit,
) {
    AnimatedVisibility(visible, enter = Motion.fadeEnter, exit = Motion.fadeExit) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = "Close menu",
                    onClick = onDismiss,
                ),
        ) {
            Column(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(Motion.menu, 0.9f, MenuOrigin),
                        exit = scaleOut(Motion.menu, 0.9f, MenuOrigin),
                    )
                    .statusBarsPadding()
                    .padding(start = 16.dp, top = 59.dp)
                    .width(280.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(LocalSkin.current.card)
                    // Taps between the rows stay in the menu.
                    .pointerInput(Unit) { detectTapGestures {} }
                    .padding(8.dp),
            ) {
                MenuRow(
                    icon = loupeIcon(R.drawable.ic_size),
                    title = "Show whole video",
                    note = "Your frame stays saved",
                    onClick = onShowWhole,
                )
                MenuRow(
                    icon = loupeIcon(R.drawable.ic_crop),
                    title = "Change frame",
                    note = "Move, zoom or reshape it",
                    onClick = onChange,
                )
                MenuRow(
                    icon = loupeIcon(R.drawable.ic_unlock),
                    title = "Unlock",
                    note = "Open this video as normal",
                    onClick = onUnlock,
                )
            }
        }
    }
}

private val MenuOrigin = TransformOrigin(0.34f, 0f)

@Composable
private fun MenuRow(icon: ImageVector, title: String, note: String, onClick: () -> Unit) {
    IconRow(
        icon = icon,
        title = title,
        note = note,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    )
}
