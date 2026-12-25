package com.sira.loupe.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.theme.GlassLabel
import com.sira.loupe.ui.theme.GrowOrigin

/** Square thumbnail cell with a duration pill on videos. */
@Composable
fun MediaCell(
    item: MediaItem,
    onOpen: (GrowOrigin) -> Unit,
    modifier: Modifier = Modifier,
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
                onClick = { onOpen(cell.growOrigin()) },
            ),
    ) {
        Thumbnail(uri = item.contentUri, contentDescription = null)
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

/** Where a cell is, read only when it is tapped. */
class CellBounds {
    var coordinates: LayoutCoordinates? = null

    fun growOrigin(): GrowOrigin {
        val cell = coordinates?.takeIf { it.isAttached } ?: return GrowOrigin.Center
        return GrowOrigin.over(cell.boundsInRoot(), cell.findRootCoordinates().size.toSize())
    }
}
