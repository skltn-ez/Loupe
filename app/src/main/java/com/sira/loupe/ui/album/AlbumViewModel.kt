package com.sira.loupe.ui.album

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.Album
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AlbumUiState(
    val album: Album? = null,
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
)

class AlbumViewModel(
    private val repository: MediaRepository,
    private val albumId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(AlbumUiState())
    val state: StateFlow<AlbumUiState> = _state.asStateFlow()

    // Declared before init, which starts the first load.
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    /** Reloads the album, keeping the current one on screen meanwhile. */
    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val album = repository.loadAlbum(albumId)
            _state.value = AlbumUiState(
                album = album,
                isLoading = false,
                notFound = album == null,
            )
        }
    }
}
