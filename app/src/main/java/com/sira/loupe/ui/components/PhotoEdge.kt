package com.sira.loupe.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.theme.LocalSkin

private val TileCorner = 4.dp

/** Corners of every photo in a grid. */
val TileShape = RoundedCornerShape(TileCorner)

/**
 * A thin line just inside a photo, so that one in the page's own color still shows where it
 * ends. Drawn straight onto the photo, without a layer of its own.
 */
@Composable
fun Modifier.photoEdge(corner: Dp = TileCorner): Modifier {
    val color = LocalSkin.current.photoEdge
    return drawWithContent {
        drawContent()
        val line = 1.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(line / 2, line / 2),
            size = Size(size.width - line, size.height - line),
            cornerRadius = CornerRadius((corner.toPx() - line / 2).coerceAtLeast(0f)),
            style = Stroke(line),
        )
    }
}
