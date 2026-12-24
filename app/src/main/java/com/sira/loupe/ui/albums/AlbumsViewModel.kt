package com.sira.loupe.ui.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.Album
import com.sira.loupe.data.MediaRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AlbumsUiState(
    val albums: List<Album> = emptyList(),
    val isLoading: Boolean = true,
)

class AlbumsViewModel(private val repository: MediaRepository) : ViewModel() {

    private val _state = MutableStateFlow(AlbumsUiState())
    val state: StateFlow<AlbumsUiState> = _state.asStateFlow()

    // Declared before init, which starts the first load.
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    /** Reloads the list, keeping the current one on screen meanwhile. */
    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.value = AlbumsUiState(
                albums = repository.loadAlbums(),
                isLoading = false,
            )
        }
    }
}
