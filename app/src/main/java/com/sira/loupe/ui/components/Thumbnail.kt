package com.sira.loupe.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.sira.loupe.ui.theme.Motion

/** Cropped thumbnail that fades in on first load (cached ones show at once). */
@Composable
fun Thumbnail(uri: String, contentDescription: String?) {
    val context = LocalContext.current
    val request = remember(context, uri) {
        ImageRequest.Builder(context)
            .data(ThumbnailOf(uri))
            .fetcherFactory(ThumbnailFetcher.Factory, ThumbnailOf::class)
            .memoryCacheKey("thumbnail:$uri")
            .crossfade(Motion.THUMBNAIL_FADE_MS)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}
