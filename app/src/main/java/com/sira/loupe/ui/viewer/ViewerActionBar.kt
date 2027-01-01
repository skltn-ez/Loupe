package com.sira.loupe.ui.viewer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.ui.components.LocalPlate
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.frosted
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.pillInk
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.Motion

/**
 * Pill with the actions for what is on screen, or for a selection in a grid. An
 * action without a callback is left out.
 */
@Composable
fun ViewerActionBar(
    isFavorite: Boolean,
    onShare: () -> Unit,
    onFavorite: (() -> Unit)?,
    onTrash: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onCrop: (() -> Unit)? = null,
    /** Holding the crop button. */
    onEdit: (() -> Unit)? = null,
    /** [onCrop] saves the part on screen at once. */
    savesPart: Boolean = false,
    onMinimize: (() -> Unit)? = null,
    onDetails: (() -> Unit)? = null,
    /** Icons without a pill around them, from edge to edge. */
    spread: Boolean = false,
) {
    // The heart settles with a small bounce when turned on.
    val heartScale = animateFloatAsState(
        targetValue = if (isFavorite) 1.1f else 1f,
        animationSpec = Motion.heartPop,
        label = "heartScale",
    )
    // On glass a solid pill marks a favorite too; on a plate the filled heart says enough.
    val onPlate = LocalPlate.current != null
    val selectedFill = LocalSkin.current.glassSelected
    val heartFill by animateColorAsState(
        selectedFill.copy(alpha = if (isFavorite && !onPlate) 1f else 0f),
        label = "heartFill",
    )
    val cell = if (spread) 52.dp else if (onPlate) 66.dp else 64.dp
    Row(
        modifier = modifier
            .then(if (spread) Modifier.widthIn(max = 480.dp).fillMaxWidth() else Modifier)
            .frosted(PillShape)
            .padding(horizontal = if (spread) 0.dp else if (onPlate) 10.dp else 4.dp, vertical = if (onPlate) 6.dp else 4.dp),
        horizontalArrangement = when {
            spread -> Arrangement.SpaceBetween
            onPlate -> Arrangement.Start
            else -> Arrangement.spacedBy(4.dp)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onFavorite != null) {
            ActionIcon(
                icon = loupeIcon(if (isFavorite) R.drawable.ic_heart_fill else R.drawable.ic_heart),
                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                onClick = onFavorite,
                width = cell,
                fill = heartFill,
                iconScale = heartScale,
            )
        }
        if (onCrop != null) {
            ActionIcon(
                icon = loupeIcon(R.drawable.ic_crop),
                contentDescription = if (savesPart) "Save this part as a photo" else "Crop and rotate",
                onClick = onCrop,
                width = cell,
                onLongClick = onEdit,
            )
        }
        if (onMinimize != null) {
            ActionIcon(loupeIcon(R.drawable.ic_mini), "Open miniplayer", onMinimize, cell)
        }
        if (onDetails != null) {
            ActionIcon(loupeIcon(R.drawable.ic_info), "Details", onDetails, cell)
        }
        ActionIcon(loupeIcon(R.drawable.ic_share), "Share", onShare, cell)
        if (onTrash != null) {
            ActionIcon(loupeIcon(R.drawable.ic_trash), "Move to trash", onTrash, cell)
        }
    }
}

@Composable
private fun RowScope.ActionIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    width: Dp,
    fill: Color = Color.Transparent,
    iconScale: State<Float>? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            // Gives way evenly on a narrow phone.
            .weight(1f, fill = false)
            .pressScale(interactionSource)
            .size(width, 44.dp)
            .clip(PillShape)
            .background(fill)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onLongClickLabel = "Crop and rotate",
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = pillInk(),
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconScale?.value ?: 1f
                    scaleY = iconScale?.value ?: 1f
                },
        )
    }
}
