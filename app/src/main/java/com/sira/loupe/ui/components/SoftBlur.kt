package com.sira.loupe.ui.components

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.max

/**
 * Shrinks an image to [EDGE] px and blurs it once, off the main thread. Stretched over the
 * screen it looks like a heavy live blur but costs no more to draw than any image, which
 * matters because every frosted pill draws it again.
 */
class BackdropBlur : Transformation() {

    override val cacheKey = "backdrop-blur-$EDGE-$RADIUS"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val ratio = EDGE.toFloat() / max(input.width, input.height)
        val width = (input.width * ratio).toInt().coerceAtLeast(1)
        val height = (input.height * ratio).toInt().coerceAtLeast(1)
        val small = input.scale(width, height)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        val blurred = SoftBlur.blur(pixels, width, height, RADIUS)
        return createBitmap(width, height).apply {
            setPixels(blurred, 0, width, 0, 0, width, height)
        }
    }

    private companion object {
        const val EDGE = 64
        const val RADIUS = 5
    }
}

/** Three box blurs in each direction, close to a Gaussian. Edge pixels repeat outwards. */
object SoftBlur {

    fun blur(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
        var current = pixels
        repeat(3) {
            current = blurLines(current, lines = height, length = width, 1, width, radius)
            current = blurLines(current, lines = width, length = height, width, 1, radius)
        }
        return current
    }

    private fun blurLines(
        source: IntArray,
        lines: Int,
        length: Int,
        step: Int,
        lineStep: Int,
        radius: Int,
    ): IntArray {
        val result = IntArray(source.size)
        val window = 2 * radius + 1
        for (line in 0 until lines) {
            for (position in 0 until length) {
                var red = 0
                var green = 0
                var blue = 0
                for (offset in -radius..radius) {
                    val near = (position + offset).coerceIn(0, length - 1)
                    val color = source[line * lineStep + near * step]
                    red += color shr 16 and 0xFF
                    green += color shr 8 and 0xFF
                    blue += color and 0xFF
                }
                fun average(sum: Int) = (sum + window / 2) / window
                result[line * lineStep + position * step] = 0xFF shl 24 or
                    (average(red) shl 16) or (average(green) shl 8) or average(blue)
            }
        }
        return result
    }
}
