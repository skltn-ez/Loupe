package com.sira.loupe.ui.grid

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.sira.loupe.data.MediaItem
import com.sira.loupe.settings.PhotoSize
import com.sira.loupe.ui.theme.Motion
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What a pinch needs to know about the grid, read when one starts. */
class PinchGrid(
    val pixels: MosaicPixels,
    val titleHeight: Int,
    val bottomSpace: Int,
)

/**
 * A pinch that resizes the photos of a grid. The grid zooms with the fingers and fades from its
 * rows at one size to those at the next. While that lasts it is drawn straight from the
 * thumbnails, and the list below only changes once it has settled.
 */
@Stable
class GridPinch(
    private val mosaic: MosaicState,
    private val scope: CoroutineScope,
    private val images: (List<MediaItem>) -> PinchImages,
) {
    /** The photos around the fingers at every size. */
    class Scene(
        val frames: List<PinchFrame>,
        val images: PinchImages,
        val anchorUri: String,
        val viewport: Float,
        val pivotX: Float,
    )

    var grid: () -> PinchGrid? = { null }
    var onPhotoSize: (PhotoSize) -> Unit = {}

    var scene by mutableStateOf<Scene?>(null)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    private var focusY by mutableFloatStateOf(0f)

    private var origin = 0
    private var startLevel = 0f
    private var zoom = 1f
    private var settling: Job? = null

    val isActive: Boolean get() = scene != null

    /** Begins with the fingers around [center], or takes hold of photos still settling. */
    fun start(center: Offset): Boolean {
        settling?.cancel()
        settling = null
        zoom = 1f
        if (scene != null) {
            startLevel = level
            return true
        }
        val grid = grid() ?: return false
        val hold = mosaic.nearestPhoto(center, grid.pixels) ?: return false
        val viewport = mosaic.list.layoutInfo.viewportSize.height.toFloat()
        val rows = PhotoSize.entries.map(mosaic::rowsAt)
        if (rows.any { it.isEmpty() }) return false
        val frames = rows.map {
            PinchFrame.around(
                it, hold.anchor, grid.pixels, viewport * REACH, grid.titleHeight, grid.bottomSpace,
            )
        }
        origin = mosaic.size.ordinal
        startLevel = origin.toFloat()
        level = startLevel
        focusY = center.y
        val new = Scene(
            frames = frames,
            images = images(frames.flatMap { it.tiles }.map { it.item }.distinct()),
            anchorUri = hold.uri,
            viewport = viewport,
            pivotX = center.x,
        )
        scene = new
        for (size in origin - 1..origin + 1) {
            if (size in frames.indices) new.load(size, onlyMissing = true)
        }
        return true
    }

    fun move(zoomBy: Float, panY: Float) {
        zoom *= zoomBy
        level = PinchLevel.after(startLevel, zoom)
        focusY += panY
    }

    /** Lets go: the photos go on to the nearest size and the list takes over from there. */
    fun release() {
        val scene = scene ?: return
        val target = PinchLevel.settle(origin, level)
        origin = target
        scene.load(target, onlyMissing = false)
        settling = scope.launch {
            animate(level, target.toFloat(), animationSpec = Motion.photoSize) { value, _ ->
                level = value
            }
            val size = PhotoSize.entries[target]
            val rowTop = scene.frames[target].let { it.place(focusY, scene.viewport) + it.rowTop }
            mosaic.goTo(scene.anchorUri, rowTop.roundToInt(), size)
            if (size != mosaic.size) onPhotoSize(size)
            // Shows the list again once it has its new rows and has had time to draw them.
            var frames = 0
            while (mosaic.size != size && frames++ < MAX_WAIT_FRAMES) withFrameNanos { }
            repeat(2) { withFrameNanos { } }
            this@GridPinch.scene = null
        }
    }

    private fun Scene.load(size: Int, onlyMissing: Boolean) {
        val frame = frames[size]
        val y = frame.place(focusY, viewport)
        for (tile in frame.tiles) {
            val at = tile.bounds
            if (at.bottom + y > 0f && at.top + y < viewport) {
                images.load(tile.item, at.width.roundToInt(), at.height.roundToInt(), onlyMissing)
            }
        }
    }

    // ---- what is on screen right now, read while drawing ----

    /** One size's [frame], with its anchor point at height [y] and zoomed by [scale] around [pivot]. */
    class Layer(val frame: PinchFrame, val y: Float, val scale: Float, val pivot: Offset) {
        /** Where [bounds] in the frame is on screen. */
        fun onScreen(bounds: Rect) = Rect(
            pivot.x + (bounds.left - pivot.x) * scale,
            pivot.y + (bounds.top + y - pivot.y) * scale,
            pivot.x + (bounds.right - pivot.x) * scale,
            pivot.y + (bounds.bottom + y - pivot.y) * scale,
        )
    }

    /** How far the grid is on its way from [smaller] to [larger] photos. */
    class Zoom(val smaller: Layer, val larger: Layer, val share: Float) {
        /** How much [larger] covers [smaller]. The fade keeps to the middle of the way. */
        val fade: Float = ((share - 0.15f) / 0.7f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

        /** The pinched photo, which goes from one place to the other in one piece. */
        val held: Rect = lerp(
            smaller.onScreen(smaller.frame.held.bounds),
            larger.onScreen(larger.frame.held.bounds),
            share,
        )
    }

    fun zoomNow(scene: Scene): Zoom {
        val at = level.coerceIn(0f, PinchLevel.last.toFloat())
        val lower = floor(at).toInt().coerceAtMost(PinchLevel.last - 1)
        // Fingers can drag the photos on beyond the screen, but it must stay covered.
        val pivot = Offset(scene.pivotX, focusY.coerceIn(0f, scene.viewport))
        fun layer(size: Int): Layer {
            val frame = scene.frames[size]
            val scale = PinchLevel.rowHeight(at) / PhotoSize.entries[size].rowHeight
            return Layer(
                frame, frame.place(focusY, scene.viewport), scale * PinchLevel.stretch(level), pivot,
            )
        }
        return Zoom(layer(lower), layer(lower + 1), share = at - lower)
    }

    /** Pixels scrolled from the top, as the photos are drawn now. */
    fun scrolledFromTop(): Float {
        val scene = scene ?: return mosaic.list.scrolledFromTop()
        val zoom = zoomNow(scene)
        val layer = if (zoom.fade < 0.5f) zoom.smaller else zoom.larger
        val top = layer.frame.titleTop ?: return Float.POSITIVE_INFINITY
        return (-(top + layer.y)).coerceAtLeast(0f)
    }

    private companion object {
        const val MAX_WAIT_FRAMES = 30

        /** Medium photos shrunk to small ones show this many screens of them, and a bit. */
        const val REACH = 1.8f
    }
}

/** Pinch the grid to change how big photos are, with the pinched photo under the fingers. */
fun Modifier.pinchToResize(pinch: GridPinch): Modifier = pointerInput(pinch) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (pinch.isActive) down.consume()
        var pinching = false
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } > 1) {
                    if (pinching) {
                        pinch.move(event.calculateZoom(), event.calculatePan().y)
                    } else {
                        pinching = pinch.start(event.center())
                    }
                    // Neither a scroll nor a tap.
                    event.changes.forEach { it.consume() }
                } else {
                    if (pinching) pinch.release()
                    pinching = false
                    if (pinch.isActive) event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        } finally {
            if (pinching) pinch.release()
        }
    }
}

private fun PointerEvent.center(): Offset {
    val fingers = changes.filter { it.pressed }
    return fingers.fold(Offset.Zero) { sum, it -> sum + it.position } / fingers.size.toFloat()
}
