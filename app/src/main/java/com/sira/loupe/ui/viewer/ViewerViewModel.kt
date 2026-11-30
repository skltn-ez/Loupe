package com.sira.loupe.ui.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaRepository
import com.sira.loupe.data.ViewerItems
import com.sira.loupe.data.ViewerSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ViewerUiState(
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = true,
)

class ViewerViewModel(
    private val repository: MediaRepository,
    sourceKey: String,
) : ViewModel() {

    val source: ViewerSource = ViewerSource.decode(sourceKey)

    private val _state = MutableStateFlow(ViewerUiState())
    val state: StateFlow<ViewerUiState> = _state.asStateFlow()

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
}
