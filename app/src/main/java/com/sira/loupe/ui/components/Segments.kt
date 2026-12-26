package com.sira.loupe.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.Motion

/** A choice between a few options, with one pill that springs to the selected one. */
@Composable
fun Segments(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    cellWidth: Dp,
    modifier: Modifier = Modifier,
    /** Flat color for a control on a card; null for glass on a photo. */
    track: Color? = null,
    /** The selected option on a flat [track]; on glass it is the theme's own. */
    pill: Color = Color.White,
    label: (Int) -> String,
    cell: @Composable (index: Int, selected: Boolean) -> Unit,
) {
    val position = animateFloatAsState(
        targetValue = selected.toFloat(),
        animationSpec = Motion.navLens,
        label = "segment",
    )
    Box(
        modifier = modifier
            .height(52.dp)
            .frosted(PillShape, fill = track)
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = position.value * cellWidth.toPx() }
                .size(cellWidth, 44.dp)
                .then(
                    if (track == null) {
                        Modifier.selectedOnGlass(LocalSkin.current.glassSelected)
                    } else {
                        Modifier.background(pill, PillShape)
                    },
                ),
        )
        Row(modifier = Modifier.selectableGroup()) {
            repeat(count) { index ->
                Box(
                    modifier = Modifier
                        .size(cellWidth, 44.dp)
                        .clip(PillShape)
                        .selectable(
                            selected = index == selected,
                            interactionSource = null,
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) },
                        )
                        .semantics { contentDescription = label(index) },
                    contentAlignment = Alignment.Center,
                ) { cell(index, index == selected) }
            }
        }
    }
}
