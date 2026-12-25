package com.sira.loupe.ui.viewer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
    muted: Boolean = false,
    onToggleMute: (() -> Unit)? = null,
    onSaveFrame: (() -> Unit)? = null,
    onCrop: (() -> Unit)? = null,
    onDetails: (() -> Unit)? = null,
) {
    // The heart settles with a small bounce when turned on.
    val heartScale = animateFloatAsState(
        targetValue = if (isFavorite) 1.1f else 1f,
        animationSpec = Motion.heartPop,
        label = "heartScale",
    )
    // On glass a white pill marks a favorite too; on a plate the filled heart says enough.
    val onPlate = LocalPlate.current != null
    val heartFill by animateColorAsState(
        if (isFavorite && !onPlate) Color.White else Color.White.copy(alpha = 0f),
        label = "heartFill",
    )
    // Six actions fit across a phone only when each is a little narrower.
    val cell = when {
        onToggleMute != null -> 50.dp
        onPlate -> 66.dp
        else -> 64.dp
    }
    Row(
        modifier = modifier
            .frosted(PillShape)
            .padding(horizontal = if (onPlate) 10.dp else 4.dp, vertical = if (onPlate) 6.dp else 4.dp),
        horizontalArrangement = Arrangement.spacedBy(if (onPlate) 0.dp else 4.dp),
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
        if (onToggleMute != null) {
            ActionIcon(
                icon = loupeIcon(if (muted) R.drawable.ic_muted else R.drawable.ic_sound),
                contentDescription = if (muted) "Unmute" else "Mute",
                onClick = onToggleMute,
                width = cell,
            )
        }
        if (onSaveFrame != null) {
            ActionIcon(
                icon = loupeIcon(R.drawable.ic_camera),
                contentDescription = "Save this frame as a photo",
                onClick = onSaveFrame,
                width = cell,
            )
        }
        if (onCrop != null) {
            ActionIcon(loupeIcon(R.drawable.ic_crop), "Crop and rotate", onCrop, cell)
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
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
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
