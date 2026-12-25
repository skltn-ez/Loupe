package com.sira.loupe.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.core.graphics.createBitmap
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Adds photos to the phone's library, in Pictures/Loupe. */
object PhotoSaver {

    private const val JPEG_QUALITY = 95
    private val nameFormat = DateTimeFormatter.ofPattern("'Loupe_'yyyyMMdd_HHmmss_SSS'.jpg'", Locale.US)

    fun fileName(now: Instant, zone: ZoneId): String = nameFormat.format(now.atZone(zone))

    /** False if the phone couldn't save it, for example because it is full. */
    suspend fun save(
        context: Context,
        bitmap: Bitmap,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName(now, zone))
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Loupe")
            put(MediaStore.MediaColumns.DATE_TAKEN, now.toEpochMilli())
            // Hidden from other apps until it is complete.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = try {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        } catch (_: IllegalStateException) {
            null
        } ?: return@withContext false
        val written = try {
            resolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
            } ?: false
        } catch (_: IOException) {
            false
        }
        if (written) {
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null,
            )
        } else {
            resolver.delete(uri, null, null)
        }
        written
    }

    /** The [part] of [picture], with even sides. */
    fun crop(picture: Bitmap, part: FrameRect): Bitmap {
        val area = cropArea(picture.width, picture.height, part)
        return Bitmap.createBitmap(picture, area.x, area.y, area.width, area.height)
    }

    data class CropArea(val x: Int, val y: Int, val width: Int, val height: Int)

    fun cropArea(width: Int, height: Int, part: FrameRect): CropArea {
        val cropWidth = evenShare(part.width, width)
        val cropHeight = evenShare(part.height, height)
        return CropArea(
            x = (part.x * width).toInt().coerceIn(0, width - cropWidth),
            y = (part.y * height).toInt().coerceIn(0, height - cropHeight),
            width = cropWidth,
            height = cropHeight,
        )
    }

    private fun evenShare(share: Float, whole: Int): Int =
        (Math.round(share * whole / 2) * 2).coerceIn(minOf(2, whole), whole)
}
