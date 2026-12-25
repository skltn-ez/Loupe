package com.sira.loupe.ui.player

import android.graphics.Bitmap
import android.view.TextureView
import androidx.media3.common.Player

/**
 * Binds the single player to the TextureView showing it: a viewer page or the miniplayer.
 * Identity-checked so a stale view's detach can never clear a newer binding.
 */
internal class VideoSurfaceController(private val player: Player) {
    private var bound: TextureView? = null

    fun attach(textureView: TextureView) {
        bound = textureView
        player.setVideoTextureView(textureView)
    }

    fun detach(textureView: TextureView) {
        if (bound === textureView) {
            bound = null
            player.setVideoTextureView(null)
        }
    }

    /** The picture on screen right now at [width] by [height], or null before the first one. */
    fun picture(width: Int, height: Int): Bitmap? =
        bound?.takeIf { it.isAvailable }?.getBitmap(width, height)
}
