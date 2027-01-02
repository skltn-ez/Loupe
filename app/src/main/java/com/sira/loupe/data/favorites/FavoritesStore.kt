package com.sira.loupe.data.favorites

import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Thin wrapper over [FavoritesDao] used by the repository layer. */
class FavoritesStore(private val dao: FavoritesDao) {

    val keys: Flow<Set<Long>> = dao.observeKeys().map { it.toSet() }

    suspend fun keysSnapshot(): Set<Long> = dao.keysSnapshot().toSet()

    suspend fun setFavorites(items: List<MediaItem>, favorite: Boolean) {
        if (favorite) {
            val now = System.currentTimeMillis()
            dao.upsertAll(items.map { FavoriteEntity(Favorites.keyFor(it), addedAt = now, it.file) })
        } else if (items.isNotEmpty()) {
            // SQLite takes only so many values at once.
            items.map(Favorites::keyFor).distinct().chunked(10_000).forEach { dao.deleteAll(it) }
        }
    }

    /** Keeps hearts on their files; [library] is everything Loupe can see right now. */
    suspend fun follow(library: List<MediaItem>) {
        val changes = Favorites.follow(dao.all(), library)
        if (changes.isNotEmpty()) dao.apply(changes)
    }
}
