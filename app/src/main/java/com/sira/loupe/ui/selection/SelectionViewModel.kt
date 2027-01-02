package com.sira.loupe.ui.selection

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.MediaRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The items picked in one screen's grid, by [Favorites.keyFor]. Knows nothing about
 * how the grid is laid out.
 */
class SelectionViewModel(private val repository: MediaRepository) : ViewModel() {

    var keys by mutableStateOf(emptySet<Long>())
        private set
    val isActive: Boolean get() = keys.isNotEmpty()

    val favoriteKeys: StateFlow<Set<Long>> = repository.favoriteKeys
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** Whether [item] is picked, or null while nothing is. */
    fun selectedOrNull(item: MediaItem): Boolean? =
        if (isActive) Favorites.keyFor(item) in keys else null

    fun toggle(item: MediaItem) {
        val key = Favorites.keyFor(item)
        keys = if (key in keys) keys - key else keys + key
    }

    fun select(picked: Set<Long>) {
        keys = picked
    }

    /** Whether all of [items] are picked, or null while nothing is. */
    fun allSelectedOrNull(items: List<MediaItem>): Boolean? =
        if (isActive) items.all { Favorites.keyFor(it) in keys } else null

    /** Picks all of [items], or lets go of them if they all were picked. */
    fun toggleAll(items: List<MediaItem>) {
        val these = items.mapTo(HashSet()) { Favorites.keyFor(it) }
        keys = if (keys.containsAll(these)) keys - these else keys + these
    }

    fun clear() {
        keys = emptySet()
    }

    /** Lets go of picked items that are no longer in [items]. */
    fun keepOnly(items: List<MediaItem>) {
        if (isActive) keys = items.mapTo(HashSet()) { Favorites.keyFor(it) }.intersect(keys)
    }

    fun setFavorite(items: List<MediaItem>, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorites(items, favorite) }
    }
}
