package com.sira.loupe.data.favorites

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Thin wrapper over [FavoritesDao] used by the repository layer. */
class FavoritesStore(private val dao: FavoritesDao) {

    val keys: Flow<Set<Long>> = dao.observeKeys().map { it.toSet() }

    suspend fun keysSnapshot(): Set<Long> = dao.keysSnapshot().toSet()

    suspend fun setFavorite(mediaId: Long, favorite: Boolean) {
        if (favorite) {
            dao.upsert(FavoriteEntity(mediaId = mediaId, addedAt = System.currentTimeMillis()))
        } else {
            dao.delete(mediaId)
        }
    }

    suspend fun deleteKeys(mediaIds: Set<Long>) {
        if (mediaIds.isNotEmpty()) dao.deleteAll(mediaIds.toList())
    }
}
