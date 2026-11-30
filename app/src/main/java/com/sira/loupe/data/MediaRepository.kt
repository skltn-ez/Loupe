package com.sira.loupe.data

interface MediaRepository {
    suspend fun loadAlbums(): List<Album>
    suspend fun loadAlbum(albumId: Long): Album?
    suspend fun loadAllMedia(): List<MediaItem>
}
