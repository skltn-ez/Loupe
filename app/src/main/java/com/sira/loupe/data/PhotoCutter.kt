package com.sira.loupe.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A part of a photo: [width] by [height] pixels around [centerX], [centerY], with the photo
 * turned clockwise by [angle] degrees.
 */
data class PhotoCut(
    val width: Int,
    val height: Int,
    val centerX: Float,
    val centerY: Float,
    val angle: Float,
)

/** A photo to look at while it is cropped, and the full size of its file. */
class CropPreview(val picture: Bitmap, val width: Int, val height: Int)

/** Reads photos and cuts parts out of them. Files are never changed. */
object PhotoCutter {

    private const val PREVIEW_SIDE = 2048

    /** Enough to read a page of small print, and little enough to do so quickly. */
    private const val READING_PIXELS = 8_000_000f

    /** Null if the photo can't be read. */
    suspend fun preview(context: Context, uri: Uri): CropPreview? = withContext(Dispatchers.IO) {
        var width = 0
        var height = 0
        val picture = decode(context, uri) { decoder, info ->
            width = info.size.width
            height = info.size.height
            val share = PREVIEW_SIDE / max(width, height).toFloat()
            if (share < 1f) {
                decoder.setTargetSize(
                    (width * share).roundToInt().coerceAtLeast(1),
                    (height * share).roundToInt().coerceAtLeast(1),
                )
            }
        }
        picture?.let { CropPreview(it, width, height) }
    }

    /** Saves [cut] of the photo at [uri] as a new photo, in full quality. */
    suspend fun saveCopy(context: Context, uri: Uri, cut: PhotoCut): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val photo = decode(context, uri) { decoder, _ ->
                    // Drawn on below, which hardware pictures can't be.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                } ?: return@withContext false
                // Two pictures this size may be more than the phone has room for.
                val copy = cut(photo, cut).also { photo.recycle() }
                PhotoSaver.save(context, copy).also { copy.recycle() }
            } catch (_: OutOfMemoryError) {
                false
            }
        }

    /** The [part] of the photo at [uri], in full quality. Null if it can't be read. */
    suspend fun part(context: Context, uri: Uri, part: FrameRect): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val photo = decode(context, uri) { decoder, _ ->
                    // Compressed later, which reads every pixel.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                photo?.let { whole ->
                    PhotoSaver.crop(whole, part).also { if (it !== whole) whole.recycle() }
                }
            } catch (_: OutOfMemoryError) {
                null
            }
        }

    fun cut(photo: Bitmap, cut: PhotoCut): Bitmap {
        val copy = Bitmap.createBitmap(
            cut.width,
            cut.height,
            Bitmap.Config.ARGB_8888,
            /* hasAlpha = */ false,
            photo.colorSpace ?: ColorSpace.get(ColorSpace.Named.SRGB),
        )
        Canvas(copy).apply {
            translate(cut.width / 2f, cut.height / 2f)
            rotate(cut.angle)
            val paint = Paint().apply { isFilterBitmap = cut.angle % 90f != 0f }
            drawBitmap(photo, -cut.centerX, -cut.centerY, paint)
        }
        return copy
    }

    /** The photo at a size good for finding text in it. Null if it can't be read. */
    suspend fun forReading(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            decode(context, uri) { decoder, info ->
                // Its pixels are read, which hardware pictures don't allow.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val share = sqrt(READING_PIXELS / (width.toFloat() * height))
                if (share < 1f) {
                    decoder.setTargetSize(
                        (width * share).roundToInt().coerceAtLeast(1),
                        (height * share).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    /** The decoder also turns the photo the way its file says it was held. */
    private fun decode(
        context: Context,
        uri: Uri,
        setUp: (ImageDecoder, ImageDecoder.ImageInfo) -> Unit,
    ): Bitmap? = try {
        ImageDecoder.decodeBitmap(
            ImageDecoder.createSource(context.contentResolver, uri),
        ) { decoder, info, _ -> setUp(decoder, info) }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
