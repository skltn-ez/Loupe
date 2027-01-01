package com.sira.loupe.ui.theme

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sira.loupe.ui.viewer.frame.Box4
import com.sira.loupe.ui.viewer.frame.FrameMath

/** A page on its way back to the tile it came from. */
@Stable
class FlyBack internal constructor(
    private val time: State<Float>,
    private val findTile: () -> Rect?,
) {
    private var lastTile: Rect? = null
    private var foundAt = 0f

    /** Read while drawing. A list that first scrolls to the tile has it a few frames late. */
    val tile: Rect?
        get() {
            val now = time.value
            if (now == 0f) lastTile = null
            val found = findTile()?.takeUnless { it.isEmpty }
            // Once it has faded partway in the middle, it goes on like that.
            if (found != null && (lastTile != null || now <= FlyBackMath.LONGEST_SEARCH)) {
                if (lastTile == null) foundAt = now
                lastTile = found
            }
            return lastTile
        }

    /** From 0, in place, to 1, at the tile. */
    val share: Float
        get() = FlyBackMath.share(time.value, if (tile != null) foundAt else FlyBackMath.LONGEST_SEARCH)

    /** The dark ground of the viewer. */
    val groundAlpha: Float get() = if (tile != null) FlyBackMath.fade(share, 0f, 0.7f) else 1f - share

    /** Buttons go first. */
    val buttonsAlpha: Float get() = FlyBackMath.fade(share, 0f, 0.25f)
}

/** Geometry of [FlyBack]. */
object FlyBackMath {
    /** The share of the time after which a page without a tile fades in the middle instead. */
    const val LONGEST_SEARCH = 0.2f

    /** How a page is drawn: scaled from its top left corner, then moved; [window] is what shows. */
    data class Look(val scale: Float, val x: Float, val y: Float, val window: Box4)

    fun share(time: Float, from: Float): Float = ((time - from) / (1f - from)).coerceIn(0f, 1f)

    /** 1 until [from], 0 after [to]. */
    fun fade(share: Float, from: Float, to: Float): Float = 1f - share(share, from, to)

    private fun share(at: Float, from: Float, to: Float) = ((at - from) / (to - from)).coerceIn(0f, 1f)

    /** [picture], a part of the page shown in [window], on its way to cover [tile]. */
    fun look(window: Box4, picture: Box4, tile: Box4, share: Float): Look {
        val covering = maxOf(tile.width / picture.width, tile.height / picture.height)
        val scale = lerp(1f, covering, share)
        return Look(
            scale = scale,
            x = lerp(picture.centerX, tile.centerX, share) - picture.centerX * scale,
            y = lerp(picture.centerY, tile.centerY, share) - picture.centerY * scale,
            window = FrameMath.mix(window, tile, share),
        )
    }
}

/**
 * [isBack] tells whether the page leaves for the one it came from, not for one on top of it, and
 * [byGesture] whether a finger is dragging it there.
 */
@Composable
fun AnimatedVisibilityScope.rememberFlyBack(
    isBack: () -> Boolean,
    byGesture: () -> Boolean,
    tile: () -> Rect?,
): FlyBack {
    val isLeaving = transition.targetState == EnterExitState.PostExit
    val goesBack = remember(isLeaving) { isLeaving && isBack() }
    val dragged = remember(isLeaving) { isLeaving && byGesture() }
    val time = transition.animateFloat(
        transitionSpec = { Motion.goBack(dragged) },
        label = "flyBack",
    ) { if (it == EnterExitState.PostExit && goesBack) 1f else 0f }
    val currentTile by rememberUpdatedState(tile)
    return remember(time) { FlyBack(time) { currentTile() } }
}

/**
 * Moves a page back to its tile. [picture] is the part of the page that ends up over the tile, for
 * a page of the given size. With [onlyPicture] the rest of the page doesn't show on the way.
 */
fun Modifier.flyBack(
    flight: FlyBack,
    onlyPicture: Boolean,
    fadeFrom: Float,
    picture: (page: Size, tile: Rect) -> Box4?,
): Modifier = graphicsLayer {
    val share = flight.share
    if (share == 0f) return@graphicsLayer
    val tile = flight.tile
    val start = tile?.let { picture(size, it) }?.takeIf { it.width > 0f && it.height > 0f }
    if (tile == null || start == null) {
        scaleX = lerp(1f, GrowOrigin.Center.scale, share)
        scaleY = scaleX
        alpha = 1f - share
        return@graphicsLayer
    }
    val page = Box4(0f, 0f, size.width, size.height)
    val end = Box4(tile.left, tile.top, tile.width, tile.height)
    val look = FlyBackMath.look(if (onlyPicture) start else page, start, end, share)
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = look.scale
    scaleY = look.scale
    translationX = look.x
    translationY = look.y
    shape = WindowShape(
        Rect(
            left = (look.window.left - look.x) / look.scale,
            top = (look.window.top - look.y) / look.scale,
            right = (look.window.left + look.window.width - look.x) / look.scale,
            bottom = (look.window.top + look.window.height - look.y) / look.scale,
        ),
        corner = TILE_CORNER.toPx() * share / look.scale,
    )
    clip = true
    alpha = FlyBackMath.fade(share, fadeFrom, 1f)
}

/** The corners of a tile in the grid. */
private val TILE_CORNER = 4.dp

/** Clips a layer to a part of itself. */
private data class WindowShape(val bounds: Rect, val corner: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(bounds, CornerRadius(corner)))
}
