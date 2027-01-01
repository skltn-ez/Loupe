package com.sira.loupe.ui.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaRepository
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
    private val repository: MediaRepository,
    sourceKey: String,
    startKey: Long,
    opened: MediaItem?,
    /** The list of the grid that opened the viewer, if it handed one over. */
    listed: List<MediaItem>?,
    private val onClosed: (viewer: Any) -> Unit,
) : ViewModel() {

    val source: ViewerSource = ViewerSource.decode(sourceKey)

    private val _state = MutableStateFlow(
        if (listed.isNullOrEmpty()) ViewerUiState() else ViewerUiState(listed, isLoading = false),
    )
    val state: StateFlow<ViewerUiState> = _state.asStateFlow()

    /** Live favorite keys — heart state updates instantly on toggle. */
    val favoriteIds: StateFlow<Set<Long>> = repository.favoriteKeys
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        if (_state.value.isLoading) viewModelScope.launch {
            val all = if (opened == null) mediaWith(startKey) else emptyList()
            val album = if (source is ViewerSource.Album) {
                repository.loadAlbum(source.albumId)
            } else {
                null
            }
            _state.value = ViewerUiState(
                items = ViewerItems.resolve(source, all, album, opened),
                isLoading = false,
            )
        }
    }

    /** What the tabs show, or everything if [key]'s album was switched off while it played on. */
    private suspend fun mediaWith(key: Long): List<MediaItem> {
        val shown = repository.loadEssentialMedia()
        return if (shown.any { Favorites.keyFor(it) == key }) shown else repository.loadAllMedia()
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
        onClosed(this)
    }
}
