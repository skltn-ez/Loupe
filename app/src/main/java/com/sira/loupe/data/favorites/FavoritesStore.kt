package com.sira.loupe.data.favorites

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Thin wrapper over [FavoritesDao] used by the repository layer. */
class FavoritesStore(private val dao: FavoritesDao) {

    val keys: Flow<Set<Long>> = dao.observeKeys().map { it.toSet() }

    suspend fun keysSnapshot(): Set<Long> = dao.keysSnapshot().toSet()

    suspend fun setFavorites(mediaIds: Set<Long>, favorite: Boolean) {
        if (favorite) {
            val now = System.currentTimeMillis()
            dao.upsertAll(mediaIds.map { FavoriteEntity(mediaId = it, addedAt = now) })
        } else {
            deleteKeys(mediaIds)
        }
    }

    suspend fun deleteKeys(mediaIds: Set<Long>) {
        if (mediaIds.isNotEmpty()) dao.deleteAll(mediaIds.toList())
    }
}
