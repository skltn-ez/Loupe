package com.sira.loupe.ui.grid

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import coil3.Image
import coil3.SingletonImageLoader
import coil3.toBitmap
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.components.thumbnailKey
import com.sira.loupe.ui.components.thumbnailRequest

/** The thumbnails a pinch draws, starting with those of [items] that are in memory. */
class PinchImages(private val context: Context, items: List<MediaItem>) {

    /** One thumbnail as a paint, so that it is drawn with round corners in one go. */
    class Picture(bitmap: Bitmap) {
        private val width = bitmap.width.toFloat()
        private val height = bitmap.height.toFloat()
        private val matrix = Matrix()
        private val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            .apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        /** The paint for this picture cropped to fill [bounds]. */
        fun paintFor(bounds: Rect): Paint {
            val scale = maxOf(bounds.width / width, bounds.height / height)
            matrix.setScale(scale, scale)
            matrix.postTranslate(
                bounds.center.x - width * scale / 2,
                bounds.center.y - height * scale / 2,
            )
            shader.setLocalMatrix(matrix)
            paint.shader = shader
            return paint
        }
    }

    private val loader = SingletonImageLoader.get(context)
    private val pictures = HashMap<String, Picture>()
    private var loaded by mutableIntStateOf(0)

    init {
        for (item in items) {
            loader.memoryCache?.get(thumbnailKey(item.contentUri))?.let { put(item, it.image) }
        }
    }

    /** Null until it has loaded. Read while drawing, which then follows new ones. */
    operator fun get(item: MediaItem): Picture? {
        loaded
        return pictures[item.contentUri]
    }

    /** Loads [item] for a tile of [width] by [height], into memory for the grid as well. */
    fun load(item: MediaItem, width: Int, height: Int, onlyMissing: Boolean) {
        if (onlyMissing && item.contentUri in pictures) return
        val request = thumbnailRequest(context, item.contentUri)
            .size(width, height)
            .target(onSuccess = {
                put(item, it)
                loaded++
            })
            .build()
        loader.enqueue(request)
    }

    private fun put(item: MediaItem, image: Image) {
        pictures[item.contentUri] = Picture(image.toBitmap())
    }
}
