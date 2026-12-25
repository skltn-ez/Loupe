package com.sira.loupe.data

import kotlinx.coroutines.flow.Flow

interface MediaRepository {
    /** Live set of favorite keys ([Favorites.keyFor]) for instant heart state. */
    val favoriteKeys: Flow<Set<Long>>
    suspend fun loadAlbums(): List<Album>
    suspend fun loadAlbum(albumId: Long): Album?
    suspend fun loadAllMedia(): List<MediaItem>
    /** What is in the trash, last trashed first. */
    suspend fun loadTrash(): List<MediaItem>
    suspend fun setFavorite(item: MediaItem, favorite: Boolean) =
        setFavorites(listOf(item), favorite)
    suspend fun setFavorites(items: List<MediaItem>, favorite: Boolean)
}
