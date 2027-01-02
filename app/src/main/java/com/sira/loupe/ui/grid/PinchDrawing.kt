package com.sira.loupe.ui.grid

import android.graphics.Paint as NativePaint
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.components.MarkFill
import com.sira.loupe.ui.components.SELECTED_SCALE
import com.sira.loupe.ui.components.TileTextStyle
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.selection.SelectionViewModel
import com.sira.loupe.ui.theme.GlassInk
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Skin

/** Shows the photos of [pinch] in place of the grid while there is one. */
@Composable
fun Modifier.pinchDrawing(
    pinch: GridPinch,
    title: GraphicsLayer,
    selection: SelectionViewModel,
    favorites: Set<Long>,
): Modifier {
    val skin = LocalSkin.current
    val base = LocalTextStyle.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val heart = rememberVectorPainter(loupeIcon(R.drawable.ic_heart_badge))
    val check = rememberVectorPainter(loupeIcon(R.drawable.ic_check))
    val drawing = remember(skin, base, measurer, heart, check, title, selection) {
        PinchDrawing(skin, base, measurer, heart, check, title, selection)
    }
    val hearts = rememberUpdatedState(favorites)
    return drawWithContent {
        val scene = pinch.scene
        if (scene == null) {
            drawContent()
            return@drawWithContent
        }
        val zoom = pinch.zoomNow(scene)
        with(drawing) {
            this.favorites = hearts.value
            clipRect {
                // Smaller photos are zoomed in here, so they fill the screen under the others.
                if (zoom.share < 1f) layer(zoom.smaller, scene.images)
                if (zoom.fade > 0f) fadedLayer(zoom.larger, scene.images, zoom.fade)
                photo(zoom.smaller.frame.held.item, scene.images, zoom.held)
            }
        }
    }
}

/** Draws what [com.sira.loupe.ui.components.MediaCell] and the day headers show. */
private class PinchDrawing(
    private val skin: Skin,
    private val base: TextStyle,
    private val measurer: TextMeasurer,
    private val heart: VectorPainter,
    private val check: VectorPainter,
    private val title: GraphicsLayer,
    private val selection: SelectionViewModel,
) {
    var favorites: Set<Long> = emptySet()
    private val fading = Paint()
    private val texts = HashMap<String, TextLayoutResult>()
    private val card = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply { color = skin.card.toArgb() }
    private val edge = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        color = skin.photoEdge.toArgb()
        style = NativePaint.Style.STROKE
    }

    private fun text(label: String, style: TextStyle, color: Color): TextLayoutResult {
        if (texts.size > MAX_TEXTS) texts.clear()
        return texts.getOrPut(label) {
            measurer.measure(label, base.merge(style).copy(color = color), maxLines = 1)
        }
    }

    fun DrawScope.layer(layer: GridPinch.Layer, images: PinchImages) {
        val frame = layer.frame
        withTransform({
            scale(layer.scale, layer.scale, layer.pivot)
            translate(top = layer.y)
        }) {
            frame.titleTop?.let { translate(top = it) { drawLayer(title) } }
            for (day in frame.days) {
                if (!onScreen(layer, day.top, day.top + 48.dp.toPx())) continue
                val label = text(day.label, LoupeType.day, skin.text)
                val topLeft = Offset(16.dp.toPx(), day.top + DayTop.roundToPx())
                val selected = selection.allSelectedOrNull(day.items)
                if (selected == null) {
                    drawText(label, topLeft = topLeft)
                } else {
                    mark(topLeft + Offset(0f, label.size.height / 2 - 12.dp.toPx()), selected)
                    drawText(label, topLeft = topLeft + Offset(DayIndent.toPx(), 0f))
                }
            }
            for (tile in frame.tiles) {
                if (onScreen(layer, tile.bounds.top, tile.bounds.bottom)) {
                    photo(tile.item, images, tile.bounds)
                }
            }
        }
    }

    /** The whole layer with its background, seen through as one. */
    fun DrawScope.fadedLayer(layer: GridPinch.Layer, images: PinchImages, alpha: Float) {
        val frame = layer.frame
        val page = layer.onScreen(
            Rect(0f, frame.titleTop ?: -FAR, size.width, frame.end ?: FAR),
        ).intersect(size.toRect())
        val canvas = drawContext.canvas
        fading.alpha = alpha
        canvas.saveLayer(page, fading)
        drawRect(skin.background, page.topLeft, page.size)
        layer(layer, images)
        canvas.restore()
    }

    private fun DrawScope.onScreen(layer: GridPinch.Layer, top: Float, bottom: Float): Boolean {
        val at = layer.onScreen(Rect(0f, top, 1f, bottom))
        return at.bottom > 0f && at.top < size.height
    }

    fun DrawScope.photo(item: MediaItem, images: PinchImages, bounds: Rect) {
        val picture = images[item]
        val selected = selection.selectedOrNull(item)
        val inner = if (selected == true) bounds.scaledTo(SELECTED_SCALE) else bounds
        if (picture == null || selected == true) round(bounds, card)
        if (picture != null) round(inner, picture.paintFor(inner))
        val line = 1.dp.toPx()
        edge.strokeWidth = line
        round(inner.deflate(line / 2), edge, inset = line / 2)

        if (Favorites.keyFor(item) in favorites) {
            val heartSize = 14.dp.toPx()
            translate(bounds.left + 8.dp.toPx(), bounds.bottom - 6.dp.toPx() - heartSize) {
                with(heart) { draw(Size(heartSize, heartSize)) }
            }
        }
        if (item.isVideo) {
            val length = text(MediaGrouper.formatDuration(item.durationMs), TileTextStyle, Color.White)
            drawText(
                length,
                topLeft = Offset(
                    bounds.right - 8.dp.toPx() - length.size.width,
                    bounds.bottom - 6.dp.toPx() - length.size.height,
                ),
            )
        }
        if (selected != null) mark(bounds.topLeft + Offset(6.dp.toPx(), 6.dp.toPx()), selected)
    }

    private fun DrawScope.mark(topLeft: Offset, selected: Boolean) {
        val radius = 12.dp.toPx()
        val ring = 1.5.dp.toPx()
        val center = topLeft + Offset(radius, radius)
        drawCircle(if (selected) Color.White else MarkFill, radius, center)
        drawCircle(Color.White, radius - ring / 2, center, style = Stroke(ring))
        if (selected) {
            val icon = 16.dp.toPx()
            translate(center.x - icon / 2, center.y - icon / 2) {
                with(check) { draw(Size(icon, icon), colorFilter = CheckColor) }
            }
        }
    }

    private fun DrawScope.round(bounds: Rect, paint: NativePaint, inset: Float = 0f) {
        val corner = 4.dp.toPx() - inset
        drawIntoCanvas {
            it.nativeCanvas.drawRoundRect(
                bounds.left, bounds.top, bounds.right, bounds.bottom, corner, corner, paint,
            )
        }
    }

    private fun Rect.scaledTo(scale: Float) = Rect(
        center - Offset(width, height) * (scale / 2),
        Size(width * scale, height * scale),
    )

    private companion object {
        const val MAX_TEXTS = 300
        const val FAR = 1e5f
        val CheckColor = ColorFilter.tint(GlassInk)
    }
}
