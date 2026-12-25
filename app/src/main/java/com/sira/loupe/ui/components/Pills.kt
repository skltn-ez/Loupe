package com.sira.loupe.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType

val PillShape = RoundedCornerShape(percent = 50)

/** One of Loupe's own icons, with thinner lines on a plate. */
@Composable
fun loupeIcon(@DrawableRes id: Int): ImageVector {
    val icon = ImageVector.vectorResource(id)
    if (LocalPlate.current == null) return icon
    return remember(icon) { icon.withLines(PLATE_LINES) }
}

private const val PLATE_LINES = 1.5f

@Composable
private fun pillStyle(): TextStyle =
    if (LocalPlate.current == null) LoupeType.pill else LoupeType.plate

/** Icon and label button: glass, or a flat [fill] with [ink] on it. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    fill: Color? = null,
    ink: Color = pillInk(fill),
    height: Dp = 44.dp,
    style: TextStyle = pillStyle(),
    contentPadding: PaddingValues = PaddingValues(
        start = if (icon == null) 16.dp else 13.dp,
        end = 16.dp,
    ),
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.95f)
            .height(height)
            .frosted(PillShape, fill = fill)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(if (height > 44.dp) 18.dp else 16.dp),
            )
        }
        Text(
            text = text,
            color = ink,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The one main action on a screen, in the theme's own color. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    PillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        fill = LocalSkin.current.primary,
        ink = LocalSkin.current.onPrimary,
        height = 52.dp,
        style = LoupeType.button,
        contentPadding = PaddingValues(horizontal = 24.dp),
    )
}

/** Round button, or a pill when [width] is more than [size]: glass, or a flat [fill] where there is nothing to blur. */
@Composable
fun PillIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color? = null,
    tint: Color = pillInk(fill),
    size: Dp = 44.dp,
    iconSize: Dp = if (size <= 44.dp) 20.dp else size * 0.42f,
    width: Dp = size,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interactionSource)
            .size(width, size)
            .frosted(PillShape, fill = fill)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Text in a pill that isn't a button. */
@Composable
fun PillLabel(
    text: String,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    icon: ImageVector? = null,
    fill: Color? = null,
) {
    Row(
        modifier = modifier
            .height(height)
            .frosted(PillShape, fill = fill)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = pillInk(fill),
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            color = pillInk(fill),
            style = if (height < 32.dp) LoupeType.tile else pillStyle(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Centered empty state: an icon over one short line. */
@Composable
fun EmptyState(text: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .size(112.dp, 64.dp)
                .background(LocalSkin.current.card, PillShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LocalSkin.current.text,
                modifier = Modifier.size(30.dp),
            )
        }
        Text(text = text, color = LocalSkin.current.quiet, style = LoupeType.button)
    }
}
