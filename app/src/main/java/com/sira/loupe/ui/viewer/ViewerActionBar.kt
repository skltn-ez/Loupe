package com.sira.loupe.ui.viewer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.frosted
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.Motion

/**
 * Bottom-center pill group per the viewer wireframes: Share, Favorite
 * (heart filled with accent when on), Trash. Shows/hides with the other
 * controls; an action without a callback is left out. On videos it sits above the scrubber pill.
 */
@Composable
fun ViewerActionBar(
    isFavorite: Boolean,
    onShare: () -> Unit,
    onFavorite: (() -> Unit)?,
    onTrash: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // The heart settles with a small bounce when turned on.
    val heartScale = animateFloatAsState(
        targetValue = if (isFavorite) 1.15f else 1f,
        animationSpec = Motion.heartPop,
        label = "heartScale",
    )
    Row(
        modifier = modifier
            .frosted(PillShape)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        ActionIcon(
            icon = Icons.Filled.Share,
            contentDescription = "Share",
            onClick = onShare,
        )
        if (onFavorite != null) ActionIcon(
            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
            tint = if (isFavorite) Accent else Color.White,
            onClick = onFavorite,
            iconScale = heartScale,
        )
        if (onTrash != null) ActionIcon(
            icon = Icons.Filled.Delete,
            contentDescription = "Move to trash",
            onClick = onTrash,
        )
    }
}

@Composable
private fun ActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
    iconScale: State<Float>? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interactionSource)
            .size(64.dp, 44.dp)
            .clip(PillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = iconScale?.value ?: 1f
                    scaleY = iconScale?.value ?: 1f
                },
        )
    }
}
