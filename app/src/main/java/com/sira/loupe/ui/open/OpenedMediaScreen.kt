package com.sira.loupe.ui.open

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.sira.loupe.LoupeApp
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaLink
import com.sira.loupe.data.MediaRepository
import com.sira.loupe.data.ViewerSource
import com.sira.loupe.ui.player.rememberPlayback
import com.sira.loupe.ui.theme.Color.Black
import com.sira.loupe.ui.viewer.ViewerScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The viewer with just the item at [uri]. */
@Composable
fun OpenedMediaScreen(uri: Uri, isVideo: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as LoupeApp
    val playback = rememberPlayback(app.settingsStore)
    val opened by produceState<MediaItem?>(null, uri) {
        value = findInLibrary(context, app.repository, uri, isVideo) ?: outsideItem(uri, isVideo)
    }

    val item = opened
    if (item == null) {
        Box(Modifier.fillMaxSize().background(Color.Black))
    } else {
        ViewerScreen(
            source = ViewerSource.Opened.encode(),
            startKey = Favorites.keyFor(item),
            playback = playback,
            onBack = onClose,
            opened = item,
        )
    }
}

/** The same item in the phone's library, so that it can be favorited and trashed. */
private suspend fun findInLibrary(
    context: Context,
    repository: MediaRepository,
    uri: Uri,
    isVideo: Boolean,
): MediaItem? {
    val mediaUri = if (uri.authority == MediaStore.AUTHORITY) {
        uri
    } else {
        withContext(Dispatchers.IO) {
            // Throws for providers that have no matching library item.
            runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull()
        }
    }
    val link = MediaLink.parse(mediaUri?.authority, mediaUri?.pathSegments.orEmpty(), isVideo)
    return link?.let { repository.findMedia(it) }
}

private fun outsideItem(uri: Uri, isVideo: Boolean) = MediaItem(
    id = MediaItem.OUTSIDE_LIBRARY_ID,
    contentUri = uri.toString(),
    isVideo = isVideo,
    dateTaken = null,
    dateAdded = 0L,
    durationMs = 0L,
    width = 0,
    height = 0,
    bucketId = null,
    bucketName = null,
)
