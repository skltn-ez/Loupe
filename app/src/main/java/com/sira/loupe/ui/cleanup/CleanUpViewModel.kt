package com.sira.loupe.ui.cleanup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sira.loupe.data.Album
import com.sira.loupe.data.AlbumMove
import com.sira.loupe.data.AlbumName
import com.sira.loupe.data.Choice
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
import kotlin.random.Random

data class CleanUpUiState(
    val piles: Piles = Piles(),
    val canUndo: Boolean = false,
    val isLoading: Boolean = true,
    /** True while files are on their way to their albums. */
    val isMoving: Boolean = false,
)

/** An item that is back among the waiting ones, and which way it had gone. */
class Undone(val key: Long, val went: Direction)

class CleanUpViewModel(
    private val repository: MediaRepository,
    private val store: DecisionStore,
    sourceKey: String,
) : ViewModel() {

    private val source = ViewerSource.decode(sourceKey)

    /** In a random order, the same one for as long as [seed] stays. */
    private var items = emptyList<MediaItem>()
    private var seed = Random.nextLong()

    /** Albums that items can go to, from [refresh]. Recent and Favorites are not albums to move to. */
    private var albums = emptyList<Album>()
    private val decisions = store.load().toMutableMap()
    private var hasFollowed = false

    /** Keys decided since this screen opened, the last one last. */
    private val history = ArrayDeque<Long>()

    /** Which way each key in [history] sent its card, so that undoing brings it back from there. */
    private val directions = HashMap<Long, Direction>()

    private val _state = MutableStateFlow(CleanUpUiState())
    val state: StateFlow<CleanUpUiState> = _state.asStateFlow()

    val favoriteKeys: StateFlow<Set<Long>> = repository.favoriteKeys
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private var refreshJob: Job? = null
    private var moveJob: Job? = null

    /** Keys of the items [moveNow] is moving: too late to choose something else for them. */
    private var movingKeys = emptySet<Long>()

    /** Reloads the items, keeping the current ones on screen meanwhile. */
    fun refresh() {
        // A move that is running reloads the items itself when it is done.
        if (moveJob?.isActive == true) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (!hasFollowed) followFiles()
            items = loadItems()
            albums = loadRealAlbums()
            val present = items.mapTo(HashSet()) { Favorites.keyFor(it) }
            history.retainAll { it in present }
            publish()
        }
    }

    /** Once per visit, before anything is shown: finds files again that Android gave new ids. */
    private suspend fun followFiles() {
        if (decisions.isNotEmpty()) {
            val now = CleanUp.follow(decisions, repository.loadAllMedia())
            store.update(decisions, now)
            decisions.clear()
            decisions += now
        }
        hasFollowed = true
    }

    /** Sets what is done with [item]. Into the album it is in already counts as keeping it. */
    fun decide(item: MediaItem, choice: Choice) {
        val key = Favorites.keyFor(item)
        if (key in movingKeys) return
        val made = if (choice is Choice.Move && choice.to == item.place) Choice.Keep else choice
        val decision = CleanUp.decision(item, made)
        decisions[key] = decision
        store.set(key, decision)
        history.remove(key)
        history += key
        directions[key] = choice.direction
        publish()
    }

    /** Takes back the last decision, unless its item is being moved right now. */
    fun undo(): Undone? {
        if (!canUndo()) return null
        val key = history.removeLastOrNull() ?: return null
        val taken = decisions.remove(key)
        val went = directions.remove(key)
        store.remove(listOf(key))
        publish()
        return if (taken != null && went != null) Undone(key, went) else null
    }

    /** Asks again about everything that was kept here, in a new order. */
    fun startOver() {
        forget(_state.value.piles.kept)
        seed = Random.nextLong()
        items = CleanUp.shuffle(items, seed)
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

    /**
     * Moves [items] to the album each was chosen for, one call per album, and keeps the ones that
     * moved. Those that could not be moved stay in the list. [onDone] gets how many could not.
     */
    fun moveNow(items: List<MediaItem>, onDone: (failed: Int) -> Unit) {
        // A second tap while the files are on their way.
        if (moveJob?.isActive == true) return
        // An old list must not come in after the new one.
        refreshJob?.cancel()
        val chosen = items.mapNotNull { item ->
            (decisions[Favorites.keyFor(item)]?.choice as? Choice.Move)?.let { item to it.to }
        }
        movingKeys = chosen.mapTo(HashSet()) { (item, _) -> Favorites.keyFor(item) }
        publish()
        moveJob = viewModelScope.launch {
            var failed = 0
            val moved = mutableListOf<MediaItem>()
            for ((place, group) in chosen.groupBy(keySelector = { it.second }, valueTransform = { it.first })) {
                val done = repository.move(group, place)
                moved += done
                failed += group.size - done.size
            }

            // Moved files can come back with other details, so they are read again before being kept.
            val reloaded = loadItems()
            val byKey = reloaded.associateBy { Favorites.keyFor(it) }
            val elsewhere = if (moved.any { Favorites.keyFor(it) !in byKey }) {
                repository.loadAllMedia().associateBy { Favorites.keyFor(it) }
            } else {
                emptyMap()
            }
            for (item in moved) {
                val key = Favorites.keyFor(item)
                val now = byKey[key] ?: elsewhere[key] ?: item
                val decision = CleanUp.decision(now, Choice.Keep)
                decisions[key] = decision
                store.set(key, decision)
                history.remove(key)
                directions.remove(key)
            }
            this@CleanUpViewModel.items = reloaded
            albums = loadRealAlbums()
            movingKeys = emptySet()
            publish()
            onDone(failed)
        }
    }

    /**
     * Where [item] can go, except the album it is in now: the real albums, then the places that
     * only collected items go to so far.
     */
    fun targetsFor(item: MediaItem): List<AlbumTarget> {
        val targets = mutableListOf<AlbumTarget>()
        for (album in albums) {
            val place = album.place ?: continue
            if (place == item.place || !AlbumMove.canMove(item, place)) continue
            targets += AlbumTarget(place, album.name, album.cover, album.count)
        }
        val real = targets.mapTo(HashSet()) { it.place }
        for ((place, collected) in _state.value.piles.toMove) {
            if (place in real || place == item.place || !AlbumMove.canMove(item, place)) continue
            targets += AlbumTarget(place, AlbumName.label(place), collected.first(), collected.size)
        }
        return targets
    }

    private suspend fun loadItems(): List<MediaItem> {
        val loaded = if (source is ViewerSource.Album) {
            ViewerItems.resolve(source, emptyList(), repository.loadAlbum(source.albumId))
        } else {
            ViewerItems.resolve(source, repository.loadEssentialMedia(), album = null)
        }
        return CleanUp.shuffle(loaded, seed)
    }

    private suspend fun loadRealAlbums() =
        repository.loadAlbums().filterNot { it.isRecent || it.isFavorites }

    private fun forget(items: List<MediaItem>) {
        val keys = items.map { Favorites.keyFor(it) }
        decisions -= keys.toSet()
        store.remove(keys)
    }

    private fun canUndo() = history.isNotEmpty() && history.last() !in movingKeys

    private fun publish() {
        _state.value = CleanUpUiState(
            piles = CleanUp.split(items, decisions),
            canUndo = canUndo(),
            isLoading = false,
            isMoving = movingKeys.isNotEmpty(),
        )
    }
}
