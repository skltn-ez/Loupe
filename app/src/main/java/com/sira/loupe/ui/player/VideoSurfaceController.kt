package com.sira.loupe.ui.player

import android.graphics.Bitmap
import android.view.TextureView
import androidx.media3.common.Player

/**
 * Binds the single player to the TextureView showing it: a viewer page or the miniplayer.
 * Identity-checked so a stale view's detach can never clear a newer binding. A view that is
 * let go keeps the last picture it got.
 */
internal class VideoSurfaceController(private val player: Player) {
    private var bound: TextureView? = null

    fun attach(textureView: TextureView) {
        if (bound === textureView) return
        bound = textureView
        player.setVideoTextureView(textureView)
    }

    fun detach(textureView: TextureView) {
        if (bound === textureView) release()
    }

    /** Leaves the player without a view until the next [attach]. */
    fun release() {
        if (bound == null) return
        bound = null
        player.setVideoTextureView(null)
    }

    /** When the picture on screen was drawn: it changes with each new frame. Null before the first one. */
    fun frameStamp(): Long? = bound?.takeIf { it.isAvailable }?.surfaceTexture?.timestamp

    /** The picture on screen right now at [width] by [height], or null before the first one. */
    fun picture(width: Int, height: Int): Bitmap? =
        bound?.takeIf { it.isAvailable }?.getBitmap(width, height)

    /** Copies the picture on screen into [into], at its size. False when no view is showing. */
    fun copyPicture(into: Bitmap): Boolean {
        val view = bound?.takeIf { it.isAvailable } ?: return false
        view.getBitmap(into)
        return true
    }
}
