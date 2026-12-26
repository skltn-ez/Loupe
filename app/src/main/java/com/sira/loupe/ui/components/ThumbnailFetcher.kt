package com.sira.loupe.ui.components

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options
import coil3.size.pxOrElse
import coil3.toUri
import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** A photo or video to show small. [sharp] ones come from the file itself, whatever that costs. */
data class ThumbnailOf(val uri: String, val sharp: Boolean = false)

/**
 * Loads small pictures from the thumbnails Android keeps for its library, which is far less
 * work than opening a full photo or video. Bigger ones come from the file itself.
 */
class ThumbnailFetcher(
    private val data: ThumbnailOf,
    private val options: Options,
    private val imageLoader: ImageLoader,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val longSide = maxOf(options.size.width.pxOrElse { 0 }, options.size.height.pxOrElse { 0 })
        val ready = if (!data.sharp && longSide in 1..MAX_SIDE) loadReady(longSide) else null
        if (ready != null) {
            return ImageFetchResult(ready.asImage(), isSampled = true, DataSource.DISK)
        }
        return imageLoader.components
            .newFetcher(data.uri.toUri(), options, imageLoader)
            ?.first?.fetch()
    }

    private suspend fun loadReady(longSide: Int): Bitmap? = turns.withPermit {
        // Scrolled past while waiting.
        currentCoroutineContext().ensureActive()
        try {
            val resolver: ContentResolver = options.context.contentResolver
            resolver.loadThumbnail(Uri.parse(data.uri), Size(longSide, longSide), null)
                .takeIf { maxOf(it.width, it.height) >= longSide * MIN_SHARPNESS }
                // Moved to graphics memory here, so that drawing it first doesn't cost a frame.
                ?.let { it.copy(Bitmap.Config.HARDWARE, false) ?: it }
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            // Files from other apps, or one that has just gone.
            null
        }
    }

    object Factory : Fetcher.Factory<ThumbnailOf> {
        override fun create(data: ThumbnailOf, options: Options, imageLoader: ImageLoader) =
            ThumbnailFetcher(data, options, imageLoader)
    }

    private companion object {
        /** Android's own thumbnails are about half a phone screen wide. */
        const val MAX_SIDE = 600

        /** Smaller than this share of the space would look too soft, even while scrolling. */
        const val MIN_SHARPNESS = 0.8f

        /** Leaves the phone's other cores free to draw. */
        val turns = Semaphore(permits = 3)
    }
}
