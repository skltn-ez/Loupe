package com.sira.loupe.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.viewer.Opening

/** Where a screen starts growing from: its first size and the point that stays still. */
data class GrowOrigin(
    val scale: Float,
    val origin: TransformOrigin,
    /** All of the tapped tile, also what is off the screen. */
    val tile: Rect? = null,
) {

    companion object {
        val Center = GrowOrigin(0.94f, TransformOrigin.Center)

        /**
         * Places a [screen]-sized page, scaled to the width of [bounds], right over
         * [bounds] at the start.
         */
        fun over(bounds: Rect, screen: Size): GrowOrigin {
            if (bounds.isEmpty || screen.isEmpty()) return Center
            val scale = (bounds.width / screen.width).coerceIn(0.1f, 0.9f)
            fun pivot(target: Float, middle: Float) = (target - scale * middle) / (1f - scale)
            return GrowOrigin(
                scale = scale,
                origin = TransformOrigin(
                    pivot(bounds.center.x, screen.width / 2f) / screen.width,
                    pivot(bounds.center.y, screen.height / 2f) / screen.height,
                ),
            )
        }
    }
}

/** What a grid hands to the viewer it opens, so that the viewer needn't load the same list again. */
private class HandedList(val source: String, val items: List<MediaItem>)

/** Remembers which cell opened the viewer and which cover opened the album. */
class GrowOrigins {
    private var viewer = GrowOrigin.Center
    private var openedKey: Long? = null
    private var viewedKey: Long? = null
    var album = GrowOrigin.Center
    private var handed: HandedList? = null

    /** The picture growing into the viewer right now. */
    var opening by mutableStateOf<Opening?>(null)

    fun handOver(source: String, items: List<MediaItem>) {
        handed = HandedList(source, items)
    }

    /** The list handed over for [source], once. */
    fun takeItems(source: String): List<MediaItem>? {
        val items = handed?.takeIf { it.source == source }?.items
        handed = null
        return items
    }

    /** The viewer has a picture of the item with [key] in place. */
    fun onShown(key: Long) {
        opening?.let { if (it.key == key) it.isShown = true }
    }

    fun openViewer(key: Long, origin: GrowOrigin) {
        viewer = origin
        openedKey = key
        viewedKey = key
    }

    fun onViewed(key: Long) {
        viewedKey = key
    }

    val viewerEnter: GrowOrigin get() = viewer

    /** After a swipe the opening cell is no longer the right one to return to. */
    val viewerExit: GrowOrigin
        get() = if (viewedKey == openedKey) viewer else GrowOrigin.Center
}

val LocalGrowOrigins = staticCompositionLocalOf { GrowOrigins() }
