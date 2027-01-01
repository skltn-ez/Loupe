package com.sira.loupe.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.sira.loupe.R
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.theme.GlassInk
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.LocalGrowOrigins
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion

internal val MarkFill = Color.Black.copy(alpha = 0.35f)

/** How far a picked photo shrinks. */
internal const val SELECTED_SCALE = 0.84f

internal val TileTextStyle = LoupeType.tile.copy(
    shadow = Shadow(Color.Black, Offset.Zero, blurRadius = 4f),
)

/**
 * A thumbnail that fills the space it is given, with the length on videos. While items are being picked,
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
    favorite: Boolean = false,
    note: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cell = remember { CellBounds() }
    val growOrigins = LocalGrowOrigins.current
    val key = Favorites.keyFor(item)
    Box(
        modifier = modifier
            .onPlaced {
                cell.coordinates = it
                growOrigins.onCellPlaced(key, it)
            }
            .pressScale(interactionSource, pressedScale = 0.96f, clip = TileShape)
            .fillMaxSize()
            .background(LocalSkin.current.card)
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
        Box(Modifier.fillMaxSize().then(selectedScale(selected)).photoEdge()) {
            Thumbnail(uri = item.contentUri, contentDescription = null, sharpen = !item.isVideo)
        }
        if (selected != null) {
            SelectionMark(
                selected = selected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            )
        }
        // Most photos have none of these, and a grid builds many tiles while it scrolls.
        if (favorite || note != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (favorite) {
                    Icon(
                        imageVector = loupeIcon(R.drawable.ic_heart_badge),
                        contentDescription = "Favorite",
                        tint = Color.Unspecified,
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (note != null) TileText(note)
            }
        }
        if (item.isVideo) {
            TileText(
                text = MediaGrouper.formatDuration(item.durationMs),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = 6.dp),
            )
        }
    }
}

/** Shrinks a picked photo. Costs nothing until something has been picked. */
@Composable
internal fun selectedScale(selected: Boolean?): Modifier {
    var used by remember { mutableStateOf(selected != null) }
    if (selected != null && !used) used = true
    if (!used) return Modifier
    val shrink = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        shrink.animateTo(if (selected == true) SELECTED_SCALE else 1f, Motion.pressDown)
    }
    return Modifier.graphicsLayer {
        scaleX = shrink.value
        scaleY = shrink.value
        shape = TileShape
        clip = true
    }
}

/** Small text on a photo, kept readable by a tight dark edge, on pale photos too. */
@Composable
private fun TileText(text: String, modifier: Modifier = Modifier) {
    Text(text = text, modifier = modifier, color = Color.White, style = TileTextStyle, maxLines = 1)
}

@Composable
internal fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(24.dp)
            .background(if (selected) Color.White else MarkFill, CircleShape)
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = loupeIcon(R.drawable.ic_check),
                contentDescription = null,
                tint = GlassInk,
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
            .copy(tile = Rect(cell.positionInRoot(), cell.size.toSize()))
    }
}
