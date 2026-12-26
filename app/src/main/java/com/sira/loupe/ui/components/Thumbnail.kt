package com.sira.loupe.ui.components

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.sira.loupe.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Where the thumbnail of [uri] is in memory, whatever its size. */
fun thumbnailKey(uri: String) = MemoryCache.Key("thumbnail:$uri")

fun thumbnailRequest(context: Context, uri: String, sharp: Boolean = false): ImageRequest.Builder =
    ImageRequest.Builder(context)
        .data(ThumbnailOf(uri, sharp))
        .fetcherFactory(ThumbnailFetcher.Factory, ThumbnailOf::class)
        .memoryCacheKey(thumbnailKey(uri))

/** Whether the grid around a thumbnail is on the move. */
val LocalIsScrolling = staticCompositionLocalOf<() -> Boolean> { { false } }

/** Cropped thumbnail that fades in on first load (cached ones show at once). */
@Composable
fun Thumbnail(
    uri: String,
    contentDescription: String?,
    /** Pixels to load it at, where that isn't the size it is shown at. */
    side: Int? = null,
    /**
     * Once scrolling rests, loads the photo itself where Android's thumbnail is smaller than the
     * tile. Not for videos, whose thumbnail can be another moment than their first frame.
     */
    sharpen: Boolean = false,
) {
    val context = LocalContext.current
    var sharp by remember(uri) { mutableStateOf(false) }
    if (sharpen && !sharp) {
        val isScrolling = LocalIsScrolling.current
        LaunchedEffect(uri, isScrolling) {
            snapshotFlow(isScrolling).collectLatest { scrolling ->
                if (!scrolling) {
                    delay(REST_MS)
                    sharp = true
                }
            }
        }
    }
    val request = remember(context, uri, side, sharp) {
        thumbnailRequest(context, uri, sharp)
            // One loaded for a smaller tile fills in until the sharper one is ready.
            .placeholderMemoryCacheKey(thumbnailKey(uri))
            // A file that can't be read in full keeps the thumbnail it has.
            .error { SingletonImageLoader.get(context).memoryCache?.get(thumbnailKey(uri))?.image }
            .crossfade(Motion.THUMBNAIL_FADE_MS)
            .apply { if (side != null) size(side) }
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}

/** Long enough not to load photos between one swipe and the next. */
private const val REST_MS = 300L
