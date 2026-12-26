package com.sira.loupe.ui.viewer

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import coil3.BitmapImage
import coil3.SingletonImageLoader
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.FrameRect
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.components.thumbnailKey
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.viewer.frame.Box4
import com.sira.loupe.ui.viewer.frame.FrameMath
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** A tapped photo or video on its way from its tile to the viewer. */
@Stable
class Opening(
    val key: Long,
    val picture: ImageBitmap,
    /** Where the tile is on screen. */
    val tile: Rect,
    /** What the viewer will show of it: less than all for a video with a locked frame. */
    val part: FrameRect,
) {
    /** The viewer has a picture of its own in place. */
    var isShown by mutableStateOf(false)

    /** The dark ground hides all that is below. Until then the viewer would show through it. */
    var isCovering by mutableStateOf(false)

    companion object {
        /** Null if there is nothing to show on the way. */
        fun of(context: Context, item: MediaItem, tile: Rect?, part: FrameRect?): Opening? {
            if (tile == null || tile.isEmpty) return null
            val thumbnail = SingletonImageLoader.get(context).memoryCache
                ?.get(thumbnailKey(item.contentUri))?.image as? BitmapImage ?: return null
            return Opening(
                key = Favorites.keyFor(item),
                picture = thumbnail.bitmap.asImageBitmap(),
                tile = tile,
                part = part ?: FrameRect.Whole,
            )
        }
    }
}

/**
 * Grows the thumbnail out of its tile over darkening ground, and stays until the viewer below
 * has the same picture in the same place, so that nothing black shows in between.
 */
@Composable
fun OpeningOverlay(opening: Opening, onDone: () -> Unit) {
    val currentOnDone by rememberUpdatedState(onDone)
    val grown = remember(opening) { Animatable(0f) }
    val alpha = remember(opening) { Animatable(1f) }
    LaunchedEffect(opening) {
        // The frame that builds the viewer takes long. Starting after it skips nothing.
        withFrameNanos {}
        grown.animateTo(1f, Motion.open) { if (value >= DARK_AT) opening.isCovering = true }
        opening.isCovering = true
        withTimeoutOrNull(LONGEST_WAIT_MS) { snapshotFlow { opening.isShown }.first { it } }
        alpha.animateTo(0f, Motion.openDone)
        currentOnDone()
    }
    Canvas(
        Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value }
            // Nothing below is ready for fingers yet.
            .pointerInput(opening) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        val share = grown.value
        val picture = opening.picture
        val aspect = picture.width.toFloat() / picture.height
        val tile = opening.tile.let { Box4(it.left, it.top, it.width, it.height) }
        val page = Box4(0f, 0f, size.width, size.height)
        val fitted = FrameMath.fitted(aspect, size.width, size.height)
        val end = FrameMath.posed(fitted, FrameMath.poseFor(opening.part, fitted, page))
        val whole = FrameMath.mix(FrameMath.covering(aspect, tile), end, share)
        val seen = FrameMath.mix(tile, FrameMath.part(opening.part, end), share)

        drawRect(Color.Black, alpha = (share / DARK_AT).coerceIn(0f, 1f))
        clipRect(seen.left, seen.top, seen.left + seen.width, seen.top + seen.height) {
            withTransform({
                translate(whole.left, whole.top)
                scale(whole.width / picture.width, whole.height / picture.height, pivot = Offset.Zero)
            }) { drawImage(picture, filterQuality = FilterQuality.Medium) }
        }
    }
}

/** How far it has grown when the ground is fully dark. */
private const val DARK_AT = 0.5f
private const val LONGEST_WAIT_MS = 1_500L
