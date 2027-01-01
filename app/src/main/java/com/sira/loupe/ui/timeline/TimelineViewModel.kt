package com.sira.loupe.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaRepository
import com.sira.loupe.data.TimelineEntry
import com.sira.loupe.data.TimelineGrouper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TimelineUiState(
    val items: List<MediaItem> = emptyList(),
    val entries: List<TimelineEntry> = emptyList(),
    val isLoading: Boolean = true,
)

class TimelineViewModel(
    private val repository: MediaRepository,
    private val videosOnly: Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(TimelineUiState())
    val state: StateFlow<TimelineUiState> = _state.asStateFlow()

    // Declared before init, which starts the first load.
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    /** Reloads the list, keeping the current one on screen meanwhile. */
    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val all = repository.loadEssentialMedia()
            val filtered = if (videosOnly) TimelineGrouper.videosOnly(all) else all
            val entries = withContext(Dispatchers.Default) {
                TimelineGrouper.buildTimeline(filtered)
            }
            _state.value = TimelineUiState(
                items = filtered,
                entries = entries,
                isLoading = false,
            )
        }
    }
}
