package com.sira.loupe.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin

/** Where a screen starts growing from: its first size and the point that stays still. */
data class GrowOrigin(val scale: Float, val origin: TransformOrigin) {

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

/** Remembers which cell opened the viewer and which cover opened the album. */
class GrowOrigins {
    private var viewer = GrowOrigin.Center
    private var openedKey: Long? = null
    private var viewedKey: Long? = null
    var album = GrowOrigin.Center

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
