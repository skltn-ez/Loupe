package com.sira.loupe.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.theme.GlassFill
import com.sira.loupe.ui.theme.GlassOnBackdrop
import kotlin.math.ceil

/**
 * The content that frosted pills blur. [frostSource] records it once and each pill
 * redraws the part behind itself, so the pills must sit outside the source.
 */
class FrostState {
    internal var layer by mutableStateOf<GraphicsLayer?>(null)
    internal var coordinates by mutableStateOf<LayoutCoordinates?>(null)
}

/** What pills blur here. Null inside the source itself, where they get a plain light fill. */
val LocalFrost = compositionLocalOf<FrostState?> { null }

private val EdgeBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.13f)),
)
private val SheenBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.06f)),
)

fun Modifier.frostSource(state: FrostState): Modifier = this then FrostSourceElement(state)

/**
 * Frosted glass in [shape]. [fill] replaces the glass with a flat color, for pills on
 * thumbnails or for a solid main action.
 */
@Composable
fun Modifier.frosted(shape: Shape, fill: Color? = null): Modifier {
    val frost = LocalFrost.current
    val glass = when {
        fill != null -> clip(shape).background(fill)
        frost == null -> clip(shape).background(GlassOnBackdrop)
        else -> clip(shape)
            .then(FrostedElement(frost))
            .background(GlassFill)
            .background(SheenBrush)
    }
    return glass.border(1.dp, EdgeBrush, shape)
}

// Not a data class: its generated copy() crashes the Compose lint check.
private class FrostSourceElement(val state: FrostState) :
    ModifierNodeElement<FrostSourceNode>() {
    override fun create() = FrostSourceNode(state)
    override fun update(node: FrostSourceNode) = node.update(state)
    override fun InspectorInfo.inspectableProperties() {
        name = "frostSource"
    }
    override fun equals(other: Any?) = other is FrostSourceElement && other.state == state
    override fun hashCode() = state.hashCode()
}

private class FrostSourceNode(private var state: FrostState) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var layer: GraphicsLayer? = null

    fun update(newState: FrostState) {
        if (newState === state) return
        disconnect()
        state = newState
        state.layer = layer
        invalidateDraw()
    }

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer().also { state.layer = it }
    }

    override fun onDetach() {
        disconnect()
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
    }

    private fun disconnect() {
        state.layer = null
        state.coordinates = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        state.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        val target = layer
        if (target == null) {
            drawContent()
            return
        }
        target.record { this@draw.drawContent() }
        drawLayer(target)
    }
}

// Not a data class, for the same reason as [FrostSourceElement].
private class FrostedElement(val state: FrostState) : ModifierNodeElement<FrostedNode>() {
    override fun create() = FrostedNode(state)
    override fun update(node: FrostedNode) {
        node.state = state
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "frosted"
    }
    override fun equals(other: Any?) = other is FrostedElement && other.state == state
    override fun hashCode() = state.hashCode()
}

private class FrostedNode(var state: FrostState) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var layer: GraphicsLayer? = null
    private var effectDensity = 0f
    private var coordinates: LayoutCoordinates? = null
    private var offset = Offset.Unspecified

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer()
        effectDensity = 0f
    }

    override fun onDetach() {
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
        coordinates = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        if (offsetInSource() != offset) invalidateDraw()
    }

    /** This pill's corner in the source's own space, so moving both together is no move. */
    private fun offsetInSource(): Offset {
        val source = state.coordinates?.takeIf { it.isAttached } ?: return Offset.Unspecified
        val pill = coordinates?.takeIf { it.isAttached } ?: return Offset.Unspecified
        return source.localPositionOf(pill, Offset.Zero)
    }

    override fun ContentDrawScope.draw() {
        val source = state.layer
        val blurred = layer
        offset = offsetInSource()
        if (source != null && blurred != null && offset != Offset.Unspecified) {
            if (effectDensity != density) {
                effectDensity = density
                blurred.renderEffect = frostEffect(BLUR_DP * density * SCALE)
            }
            // Wider than the pill, so the blur has real pixels to pull in at the edges.
            val margin = BLUR_DP * density
            blurred.record(
                size = IntSize(
                    ceil((size.width + 2 * margin) * SCALE).toInt(),
                    ceil((size.height + 2 * margin) * SCALE).toInt(),
                ),
            ) {
                scale(SCALE, SCALE, pivot = Offset.Zero) {
                    translate(margin - offset.x, margin - offset.y) { drawLayer(source) }
                }
            }
            translate(-margin, -margin) {
                scale(1f / SCALE, 1f / SCALE, pivot = Offset.Zero) { drawLayer(blurred) }
            }
        }
        drawContent()
    }

    private companion object {
        const val BLUR_DP = 20f

        /** Blurring a third-size copy looks the same and costs a ninth of the pixels. */
        const val SCALE = 1f / 3f
        const val SATURATION = 1.8f
        const val BRIGHTNESS = 0.68f

        fun frostEffect(radius: Float) = RenderEffect.createColorFilterEffect(
            android.graphics.ColorMatrixColorFilter(
                ColorMatrix().apply {
                    setToSaturation(SATURATION)
                    for (row in 0..2) for (column in 0..2) {
                        this[row, column] = this[row, column] * BRIGHTNESS
                    }
                }.values,
            ),
            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP),
        ).asComposeRenderEffect()
    }
}
