package com.sira.loupe.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.GlassLabel
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.theme.OnAccent

/**
 * Square thumbnail cell with a duration pill on videos. While items are being picked,
 * [selected] is not null and a tap calls [onSelect] instead of opening. [note] is an
 * extra label in the other bottom corner.
 */
@Composable
fun MediaCell(
    item: MediaItem,
    onOpen: (GrowOrigin) -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    note: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cell = remember { CellBounds() }
    Box(
        modifier = modifier
            .onPlaced { cell.coordinates = it }
            .pressScale(interactionSource, pressedScale = 0.96f)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = { if (selected == null) onOpen(cell.growOrigin()) else onSelect() },
            )
            // The long press itself belongs to the grid; this offers it to TalkBack.
            .semantics {
                if (selected != null) this.selected = selected
                onLongClick("Select") {
                    onSelect()
                    true
                }
            },
    ) {
        val shrink = animateFloatAsState(
            targetValue = if (selected == true) 0.84f else 1f,
            animationSpec = Motion.pressDown,
            label = "selectedScale",
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = shrink.value
                    scaleY = shrink.value
                },
        ) {
            Thumbnail(uri = item.contentUri, contentDescription = null)
        }
        if (selected != null) {
            SelectionMark(
                selected = selected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            )
        }
        if (note != null) {
            PillLabel(
                text = note,
                containerColor = GlassLabel,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
            )
        }
        if (item.isVideo) {
            PillLabel(
                text = MediaGrouper.formatDuration(item.durationMs),
                icon = Icons.Filled.PlayArrow,
                containerColor = GlassLabel,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
            )
        }
    }
}

@Composable
private fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(24.dp)
            .background(if (selected) Accent else GlassLabel, CircleShape)
            .border(1.5.dp, if (selected) Accent else Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = OnAccent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Where a cell is, read only when it is tapped. */
class CellBounds {
    var coordinates: LayoutCoordinates? = null

    fun growOrigin(): GrowOrigin {
        val cell = coordinates?.takeIf { it.isAttached } ?: return GrowOrigin.Center
        return GrowOrigin.over(cell.boundsInRoot(), cell.findRootCoordinates().size.toSize())
    }
}
