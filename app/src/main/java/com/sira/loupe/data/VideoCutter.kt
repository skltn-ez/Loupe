package com.sira.loupe.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** [cut] holds from [fromMs] of the video until the next one starts. */
data class TimedCut(val fromMs: Long, val cut: PhotoCut)

/** Saves a cropped or turned copy of a video, with its sound. The file itself never changes. */
@OptIn(UnstableApi::class)
object VideoCutter {

    private val _progress = MutableStateFlow<Int?>(null)

    /** Percent of the copy being saved; null while there is none. */
    val progress: StateFlow<Int?> = _progress.asStateFlow()

    /**
     * Saves [cuts] of the video at [uri], which shows as [width] by [height] pixels. The area jumps
     * to the next cut at its time. [cuts] must be sorted by time, not empty, and all turned by the
     * same angle and of the same shape; sizes may differ. The copy has the size of the largest cut.
     * False if that failed or another copy is still being saved. Call it on the main thread.
     */
    suspend fun saveCopy(
        context: Context,
        uri: Uri,
        cuts: List<TimedCut>,
        width: Float,
        height: Float,
    ): Boolean {
        require(cuts.isNotEmpty())
        require(cuts.zipWithNext { a, b -> a.fromMs <= b.fromMs }.all { it })
        if (_progress.value != null) return false
        _progress.value = 0
        // Transformer only writes to plain files.
        val folder = File(context.cacheDir, "video-copy")
        return try {
            val file = withContext(Dispatchers.IO) {
                // Loupe may have been stopped halfway through an earlier one.
                folder.deleteRecursively()
                folder.mkdirs()
                File(folder, "copy.mp4")
            }
            val biggest = largest(cuts)
            val share = biggest.width * biggest.height / (width * height)
            val bitrate = withContext(Dispatchers.IO) { bitrate(context, uri) }
                ?.let { copyBitrate(it, share) }
            export(context, uri, effects(cuts, width, height), bitrate, file) &&
                withContext(Dispatchers.IO) { addToLibrary(context, file) }
        } finally {
            withContext(Dispatchers.IO) { folder.deleteRecursively() }
            _progress.value = null
        }
    }

    /** Part of a picture, from -1 to 1 along each side, with 1 at the right and the top. */
    data class Part(val left: Float, val right: Float, val bottom: Float, val top: Float)

    /** Where [cut] is once the whole picture is turned and its bounds have grown to hold it. */
    fun partOf(cut: PhotoCut, width: Float, height: Float): Part {
        val radians = Math.toRadians(cut.angle.toDouble())
        val cos = cos(radians).toFloat()
        val sin = sin(radians).toFloat()
        val dx = cut.centerX - width / 2
        val dy = cut.centerY - height / 2
        val halfWidth = (abs(width * cos) + abs(height * sin)) / 2
        val halfHeight = (abs(width * sin) + abs(height * cos)) / 2
        val x = dx * cos - dy * sin
        val y = dx * sin + dy * cos
        return Part(
            left = ((x - cut.width / 2f) / halfWidth).coerceIn(-1f, 1f),
            right = ((x + cut.width / 2f) / halfWidth).coerceIn(-1f, 1f),
            bottom = (-(y + cut.height / 2f) / halfHeight).coerceIn(-1f, 1f),
            top = (-(y - cut.height / 2f) / halfHeight).coerceIn(-1f, 1f),
        )
    }

    /** The index of the last start at or before [timeMs], or 0 before the first. [startsMs] is sorted. */
    fun indexAt(startsMs: List<Long>, timeMs: Long): Int =
        startsMs.indexOfLast { it <= timeMs }.coerceAtLeast(0)

    /** The cut with the most pixels, which the copy is sized to. [cuts] must not be empty. */
    fun largest(cuts: List<TimedCut>): PhotoCut = cuts.maxBy { it.cut.width * it.cut.height }.cut

    /** Video encoders want even sides. */
    fun evenSide(side: Int): Int = (side / 2 * 2).coerceAtLeast(2)

    /** A smaller picture needs less, and encoding again a little more to look the same. */
    fun copyBitrate(original: Int, share: Float): Int =
        (original * share.coerceAtMost(1f).toDouble() * 1.25)
            .coerceIn(MIN_BITRATE, MAX_BITRATE).toInt()

    private const val MIN_BITRATE = 1_000_000.0
    private const val MAX_BITRATE = 120_000_000.0

    private fun effects(cuts: List<TimedCut>, width: Float, height: Float): List<Effect> = buildList {
        val first = cuts.first().cut
        // Ours count clockwise, these the other way.
        if (first.angle % 360f != 0f) {
            add(ScaleAndRotateTransformation.Builder().setRotationDegrees(-first.angle).build())
        }
        if (cuts.size > 1) {
            add(JumpCrop(cuts, width, height))
        } else {
            val part = partOf(first, width, height)
            add(Crop(part.left, part.right, part.bottom, part.top))
            add(
                Presentation.createForWidthAndHeight(
                    evenSide(first.width),
                    evenSide(first.height),
                    Presentation.LAYOUT_STRETCH_TO_FIT,
                ),
            )
        }
    }

    /** Shows the area that is due at each frame's time. The area jumps at each start, never glides. */
    private class JumpCrop(cuts: List<TimedCut>, width: Float, height: Float) :
        MatrixTransformation {
        private val starts = cuts.map { it.fromMs }
        private val matrices = cuts.map { matrixOf(partOf(it.cut, width, height)) }
        private val output = largest(cuts).let { Size(evenSide(it.width), evenSide(it.height)) }

        override fun configure(inputWidth: Int, inputHeight: Int): Size = output

        // Flooring to whole milliseconds changes nothing: a start at fromMs is reached at fromMs * 1000.
        override fun getMatrix(presentationTimeUs: Long): Matrix =
            matrices[indexAt(starts, Math.floorDiv(presentationTimeUs, 1000L))]
    }

    private fun matrixOf(part: Part): Matrix = Matrix().apply {
        postTranslate(-(part.left + part.right) / 2f, -(part.bottom + part.top) / 2f)
        postScale(2f / (part.right - part.left), 2f / (part.top - part.bottom))
    }

    private fun bitrate(context: Context, uri: Uri): Int? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
        } catch (_: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }

    private suspend fun export(
        context: Context,
        uri: Uri,
        effects: List<Effect>,
        bitrate: Int?,
        file: File,
    ): Boolean = coroutineScope {
        val encoders = DefaultEncoderFactory.Builder(context)
        if (bitrate != null) {
            encoders.setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder().setBitrate(bitrate).build(),
            )
        }
        val transformer = Transformer.Builder(context).setEncoderFactory(encoders.build()).build()
        val watch = launch {
            val holder = ProgressHolder()
            while (true) {
                delay(PROGRESS_MS)
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _progress.value = holder.progress
                }
            }
        }
        val isDone = suspendCancellableCoroutine { waiting ->
            transformer.addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, result: ExportResult) =
                        waiting.resume(true)

                    override fun onError(
                        composition: Composition,
                        result: ExportResult,
                        exception: ExportException,
                    ) = waiting.resume(false)
                },
            )
            waiting.invokeOnCancellation { transformer.cancel() }
            transformer.start(
                EditedMediaItem.Builder(ExoMediaItem.fromUri(uri))
                    .setEffects(Effects(emptyList(), effects))
                    .build(),
                file.path,
            )
        }
        watch.cancel()
        isDone
    }

    private const val PROGRESS_MS = 300L

    /** Beside the photos that Loupe saves. */
    private fun addToLibrary(context: Context, file: File): Boolean {
        val now = Instant.now()
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(
                MediaStore.MediaColumns.DISPLAY_NAME,
                PhotoSaver.fileName(now, ZoneId.systemDefault()).removeSuffix(".jpg") + ".mp4",
            )
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Loupe")
            put(MediaStore.MediaColumns.DATE_TAKEN, now.toEpochMilli())
            // Hidden from other apps until it is complete.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = try {
            resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        } catch (_: IllegalStateException) {
            null
        } ?: return false
        val isWritten = try {
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } != null
        } catch (_: IOException) {
            false
        }
        if (isWritten) {
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } else {
            resolver.delete(uri, null, null)
        }
        return isWritten
    }
}
