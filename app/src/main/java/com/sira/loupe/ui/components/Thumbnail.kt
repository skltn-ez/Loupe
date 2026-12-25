package com.sira.loupe.ui.components

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.sira.loupe.ui.theme.Motion

/** Where the thumbnail of [uri] is in memory, whatever its size. */
fun thumbnailKey(uri: String) = MemoryCache.Key("thumbnail:$uri")

fun thumbnailRequest(context: Context, uri: String): ImageRequest.Builder =
    ImageRequest.Builder(context)
        .data(ThumbnailOf(uri))
        .fetcherFactory(ThumbnailFetcher.Factory, ThumbnailOf::class)
        .memoryCacheKey(thumbnailKey(uri))

/** Cropped thumbnail that fades in on first load (cached ones show at once). */
@Composable
fun Thumbnail(
    uri: String,
    contentDescription: String?,
    /** Pixels to load it at, where that isn't the size it is shown at. */
    side: Int? = null,
) {
    val context = LocalContext.current
    val request = remember(context, uri, side) {
        thumbnailRequest(context, uri)
            // One loaded for a smaller tile fills in until the sharper one is ready.
            .placeholderMemoryCacheKey(thumbnailKey(uri))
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
