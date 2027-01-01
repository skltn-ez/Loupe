package com.sira.loupe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.theme.LocalSkin
import kotlin.math.ceil

/**
 * The content that frosted pills blur. [frostSource] keeps one small blurred copy of it and
 * each pill shows the part behind itself, so the pills must sit outside the source.
 */
class FrostState {
    /** The blurred copy, [BLUR_SCALE] of the real size. */
    internal var layer by mutableStateOf<GraphicsLayer?>(null)
    internal var coordinates by mutableStateOf<LayoutCoordinates?>(null)

    /** Where the source is on screen, read by the pills so that they follow a sliding page. */
    internal var position by mutableStateOf(Offset.Zero)
}

/** What pills blur here. Null inside the source itself, where they get a plain light fill. */
val LocalFrost = compositionLocalOf<FrostState?> { null }

/** The mockup's 16px CSS blur: Android's radius is about 1.7 times that. */
private const val BLUR_DP = 27f

/** Blurring a quarter-size copy looks the same and costs a sixteenth of the pixels. */
private const val BLUR_SCALE = 1f / 4f

private val ShadowColor = Color.Black.copy(alpha = 0.5f)

fun Modifier.frostSource(state: FrostState): Modifier = this then FrostSourceElement(state)

/**
 * Clear glass in the theme's colors in [shape], or the screen's [LocalPlate], for text and icons in [pillInk].
 * [fill] replaces it with a flat color.
 */
@Composable
fun Modifier.frosted(shape: Shape, fill: Color? = null): Modifier {
    val flat = fill ?: LocalPlate.current?.fill
    if (flat != null) return clip(shape).background(flat)
    val frost = LocalFrost.current
    val glass = if (frost == null) {
        clip(shape)
    } else {
        shadow(8.dp, shape, ambientColor = ShadowColor, spotColor = ShadowColor)
            .then(FrostedElement(frost))
    }
    val skin = LocalSkin.current
    return glass.background(skin.glass).border(1.5.dp, skin.glassRim, shape)
}

/** How far each step of [selectedOnGlass]'s dark edge reaches, in dp, and how dark it is. */
private val EdgeSteps = listOf(2.6f to 0.035f, 1.5f to 0.05f, 0.7f to 0.11f)

/**
 * The solid pill of the selected choice on glass, in [color]. Its soft dark edge keeps it apart
 * when the glass gets much the same color from the photos behind it. The edge is three flat shapes, not a
 * blurred shadow, because the pill changes size while it moves.
 */
fun Modifier.selectedOnGlass(color: Color): Modifier = drawBehind {
    for ((reach, alpha) in EdgeSteps) {
        val spread = reach.dp.toPx()
        drawRoundRect(
            color = Color.Black.copy(alpha = alpha),
            topLeft = Offset(-spread, 0.5.dp.toPx() - spread),
            size = Size(size.width + 2 * spread, size.height + 2 * spread),
            cornerRadius = CornerRadius(size.height / 2 + spread),
        )
    }
    drawRoundRect(color, cornerRadius = CornerRadius(size.height / 2))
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
    private var blurred: GraphicsLayer? = null
    private var effectDensity = 0f

    fun update(newState: FrostState) {
        if (newState === state) return
        disconnect()
        state = newState
        state.layer = blurred
        invalidateDraw()
    }

    override fun onAttach() {
        val graphics = requireGraphicsContext()
        layer = graphics.createGraphicsLayer()
        blurred = graphics.createGraphicsLayer().also { state.layer = it }
        effectDensity = 0f
    }

    override fun onDetach() {
        disconnect()
        val graphics = requireGraphicsContext()
        blurred?.let(graphics::releaseGraphicsLayer)
        layer?.let(graphics::releaseGraphicsLayer)
        blurred = null
        layer = null
    }

    private fun disconnect() {
        // A page that is on its way in may have taken over already.
        if (state.layer !== blurred) return
        state.layer = null
        state.coordinates = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        state.coordinates = coordinates
        state.position = coordinates.positionInRoot()
    }

    override fun ContentDrawScope.draw() {
        val target = layer
        val copy = blurred
        if (target == null || copy == null) {
            drawContent()
            return
        }
        target.record { this@draw.drawContent() }
        drawLayer(target)
        if (effectDensity != density) {
            effectDensity = density
            val radius = BLUR_DP * density * BLUR_SCALE
            copy.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
        }
        // Only drawn, and so only blurred, while a pill shows it.
        copy.record(
            size = IntSize(
                ceil(size.width * BLUR_SCALE).toInt(),
                ceil(size.height * BLUR_SCALE).toInt(),
            ),
        ) {
            scale(BLUR_SCALE, BLUR_SCALE, pivot = Offset.Zero) { drawLayer(target) }
        }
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

    private var coordinates: LayoutCoordinates? = null
    private var offset = Offset.Unspecified

    override fun onDetach() {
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

    /** The pill's size in the source against its own, so the blur stays put while the pill shrinks. */
    private fun pillScaleInSource(offset: Offset): Float {
        val source = state.coordinates?.takeIf { it.isAttached } ?: return 1f
        val pill = coordinates?.takeIf { it.isAttached } ?: return 1f
        val width = pill.size.width.toFloat()
        if (width == 0f) return 1f
        val right = source.localPositionOf(pill, Offset(width, 0f)).x - offset.x
        return (right / width).takeIf { it > 0f } ?: 1f
    }

    override fun ContentDrawScope.draw() {
        val blurred = state.layer
        state.position
        offset = offsetInSource()
        if (blurred != null && offset != Offset.Unspecified) {
            val pillScale = pillScaleInSource(offset)
            clipRect {
                translate(-offset.x / pillScale, -offset.y / pillScale) {
                    scale(
                        1f / (BLUR_SCALE * pillScale),
                        1f / (BLUR_SCALE * pillScale),
                        pivot = Offset.Zero,
                    ) {
                        drawLayer(blurred)
                    }
                }
            }
        }
        drawContent()
    }
}
