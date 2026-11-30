package com.sira.loupe.ui.viewer

import android.view.TextureView
import androidx.media3.common.Player

/**
 * Binds the viewer's single player to the TextureView of the active page.
 * Identity-checked so a stale page's detach can never clear a newer binding.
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
}
