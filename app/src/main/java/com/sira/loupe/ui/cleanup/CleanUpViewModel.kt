package com.sira.loupe.ui.cleanup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.CleanUp
import com.sira.loupe.data.DecisionStore
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaRepository
import com.sira.loupe.data.Piles
import com.sira.loupe.data.ViewerItems
import com.sira.loupe.data.ViewerSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CleanUpUiState(
    val piles: Piles = Piles(),
    val canUndo: Boolean = false,
    val isLoading: Boolean = true,
)

/** An item that is back among the waiting ones, and which way it had gone. */
class Undone(val key: Long, val wasKept: Boolean)

class CleanUpViewModel(
    private val repository: MediaRepository,
    private val store: DecisionStore,
    sourceKey: String,
) : ViewModel() {

    private val source = ViewerSource.decode(sourceKey)
    private var items = emptyList<MediaItem>()
    private val decisions = store.load().toMutableMap()

    /** Keys decided since this screen opened, the last one last. */
    private val history = ArrayDeque<Long>()

    private val _state = MutableStateFlow(CleanUpUiState())
    val state: StateFlow<CleanUpUiState> = _state.asStateFlow()

    val favoriteKeys: StateFlow<Set<Long>> = repository.favoriteKeys
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private var refreshJob: Job? = null

    /** Reloads the items, keeping the current ones on screen meanwhile. */
    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            items = if (source is ViewerSource.Album) {
                ViewerItems.resolve(source, emptyList(), repository.loadAlbum(source.albumId))
            } else {
                ViewerItems.resolve(source, repository.loadAllMedia(), album = null)
            }
            val present = items.mapTo(HashSet()) { Favorites.keyFor(it) }
            history.retainAll { it in present }
            publish()
        }
    }

    fun decide(item: MediaItem, keep: Boolean) {
        val key = Favorites.keyFor(item)
        val decision = CleanUp.decision(item, keep)
        decisions[key] = decision
        store.set(key, decision)
        history.remove(key)
        history += key
        publish()
    }

    /** Takes back the last decision. */
    fun undo(): Undone? {
        val key = history.removeLastOrNull() ?: return null
        val taken = decisions.remove(key)
        store.remove(listOf(key))
        publish()
        return taken?.let { Undone(key, it.keep) }
    }

    /** Asks again about everything that was kept here. */
    fun startOver() {
        forget(_state.value.piles.kept)
        history.clear()
        publish()
    }

    fun onTrashed(trashed: List<MediaItem>) {
        forget(trashed)
        val gone = trashed.mapTo(HashSet()) { Favorites.keyFor(it) }
        history.removeAll(gone)
        items = items.filterNot { Favorites.keyFor(it) in gone }
        publish()
        viewModelScope.launch { repository.setFavorites(trashed, false) }
        refresh()
    }

    private fun forget(items: List<MediaItem>) {
        val keys = items.map { Favorites.keyFor(it) }
        decisions -= keys.toSet()
        store.remove(keys)
    }

    private fun publish() {
        _state.value = CleanUpUiState(
            piles = CleanUp.split(items, decisions),
            canUndo = history.isNotEmpty(),
            isLoading = false,
        )
    }
}
