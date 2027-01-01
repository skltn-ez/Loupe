package com.sira.loupe.ui.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.Album
import com.sira.loupe.data.AlbumMerge
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaRepository
import com.sira.loupe.ui.Labels
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AlbumsUiState(
    val albums: List<Album> = emptyList(),
    val isLoading: Boolean = true,
    /** Ids of the picked albums. Picking is on while any is picked. */
    val picked: Set<Long> = emptySet(),
    /** A merge is running; another one can't start. */
    val merging: Boolean = false,
)

class AlbumsViewModel(private val repository: MediaRepository) : ViewModel() {

    private val _state = MutableStateFlow(AlbumsUiState())
    val state: StateFlow<AlbumsUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.UNLIMITED)

    /** One line for a Toast after each merge. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    // Declared before init, which starts the first load.
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    /** Reloads the list, keeping the current one on screen meanwhile. */
    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val albums = repository.loadAlbums()
            val ids = albums.mapTo(HashSet()) { it.id }
            _state.update { state ->
                state.copy(
                    albums = albums,
                    isLoading = false,
                    picked = state.picked intersect ids,
                )
            }
        }
    }

    /** Picks or unpicks [album]. Unpicking the last one ends picking. */
    fun togglePick(album: Album) {
        if (!AlbumMerge.canPick(album) || _state.value.merging) return
        _state.update { state ->
            val picked = if (album.id in state.picked) state.picked - album.id else state.picked + album.id
            state.copy(picked = picked)
        }
    }

    fun endPicking() {
        _state.update { it.copy(picked = emptySet()) }
    }

    /** Moves [items] into [target]'s folder, then ends picking and reloads. */
    fun merge(items: List<MediaItem>, target: Album) {
        val to = target.place ?: return
        if (_state.value.merging) return
        _state.update { it.copy(merging = true) }
        viewModelScope.launch {
            val moved = repository.move(items, to).size
            _state.update { it.copy(merging = false, picked = emptySet()) }
            refresh()
            _messages.trySend(Labels.moved(moved, items.size - moved, target.name))
        }
    }
}
