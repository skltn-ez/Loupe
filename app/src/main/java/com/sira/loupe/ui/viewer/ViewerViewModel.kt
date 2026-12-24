package com.sira.loupe.ui.viewer

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaRepository
import com.sira.loupe.data.ViewerActions
import com.sira.loupe.data.ViewerItems
import com.sira.loupe.data.ViewerSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ViewerUiState(
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = true,
)

class ViewerViewModel(
    appContext: Context,
    private val repository: MediaRepository,
    sourceKey: String,
) : ViewModel() {

    val source: ViewerSource = ViewerSource.decode(sourceKey)

    /** Single player for the whole viewer; attached to one TextureView at a time. */
    val player: Player = ExoPlayer.Builder(appContext.applicationContext).build().apply {
        repeatMode = Player.REPEAT_MODE_ONE
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        setHandleAudioBecomingNoisy(true)
    }

    private val _state = MutableStateFlow(ViewerUiState())
    val state: StateFlow<ViewerUiState> = _state.asStateFlow()

    /** Live favorite keys — heart state updates instantly on toggle. */
    val favoriteIds: StateFlow<Set<Long>> = repository.favoriteKeys
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        viewModelScope.launch {
            val all = repository.loadAllMedia()
            val album = if (source is ViewerSource.Album) {
                repository.loadAlbum(source.albumId)
            } else {
                null
            }
            _state.value = ViewerUiState(
                items = ViewerItems.resolve(source, all, album),
                isLoading = false,
            )
        }
    }

    /**
     * Share the item via ACTION_SEND + chooser with a read grant. [context]
     * must be the activity: starting from the application context throws.
     */
    fun onShare(context: Context, item: MediaItem) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = ViewerActions.shareMime(item.isVideo)
            putExtra(Intent.EXTRA_STREAM, Uri.parse(item.contentUri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, null))
    }

    /** Toggle the heart; Room flow updates [favoriteIds] for instant UI. */
    fun onToggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            val isFav = Favorites.keyFor(item) in favoriteIds.value
            repository.setFavorite(item, !isFav)
        }
    }

    /** Remove a trashed item from the pager and drop it from favorites. */
    fun removeItem(item: MediaItem) {
        viewModelScope.launch {
            repository.setFavorite(item, false)
            val key = Favorites.keyFor(item)
            _state.value = _state.value.copy(
                items = _state.value.items.filterNot { Favorites.keyFor(it) == key },
            )
        }
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
