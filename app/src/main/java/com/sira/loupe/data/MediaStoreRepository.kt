package com.sira.loupe.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.sira.loupe.data.favorites.FavoritesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class MediaStoreRepository(
    private val context: Context,
    private val favorites: FavoritesStore,
) : MediaRepository {

    override val favoriteKeys: Flow<Set<Long>> get() = favorites.keys

    override suspend fun loadAlbums(): List<Album> = withContext(Dispatchers.IO) {
        val sorted = MediaGrouper.sortByNewest(queryAllItems())
        val favoritesAlbum = favoritesAlbumOrPrune(sorted)
        MediaGrouper.groupIntoAlbums(sorted, favoritesAlbum)
    }

    override suspend fun loadAlbum(albumId: Long): Album? = withContext(Dispatchers.IO) {
        if (albumId == Album.FAVORITES_ID) {
            favoritesAlbumOrPrune(MediaGrouper.sortByNewest(queryAllItems()))
        } else {
            loadAlbums().firstOrNull { it.id == albumId }
        }
    }

    override suspend fun loadAllMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        MediaGrouper.sortByNewest(queryAllItems())
    }

    override suspend fun setFavorite(item: MediaItem, favorite: Boolean) =
        withContext(Dispatchers.IO) {
            favorites.setFavorite(Favorites.keyFor(item), favorite)
        }

    /** Builds the Favorites album and prunes favorite ids no longer in MediaStore. */
    private suspend fun favoritesAlbumOrPrune(sortedItems: List<MediaItem>): Album {
        val result = Favorites.buildAlbum(favorites.keysSnapshot(), sortedItems)
        favorites.deleteKeys(result.staleKeys)
        return result.album
    }

    private fun queryAllItems(): List<MediaItem> {
        val resolver = context.contentResolver
        return queryImages(resolver) + queryVideos(resolver)
    }

    private fun queryImages(resolver: ContentResolver): List<MediaItem> {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.ImageColumns._ID,
            MediaStore.Images.ImageColumns.DATE_TAKEN,
            MediaStore.Images.ImageColumns.DATE_ADDED,
            MediaStore.Images.ImageColumns.WIDTH,
            MediaStore.Images.ImageColumns.HEIGHT,
            MediaStore.Images.ImageColumns.BUCKET_ID,
            MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME,
        )
        val items = mutableListOf<MediaItem>()
        resolver.query(collection, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.ImageColumns._ID)
            val takenCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.DATE_TAKEN)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.ImageColumns.DATE_ADDED)
            val widthCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.WIDTH)
            val heightCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.HEIGHT)
            val bucketIdCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                items += MediaItem(
                    id = id,
                    contentUri = ContentUris.withAppendedId(collection, id).toString(),
                    isVideo = false,
                    dateTaken = if (takenCol >= 0 && !cursor.isNull(takenCol)) cursor.getLong(takenCol) else null,
                    dateAdded = cursor.getLong(addedCol),
                    durationMs = 0L,
                    width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                    height = if (heightCol >= 0) cursor.getInt(heightCol) else 0,
                    bucketId = if (bucketIdCol >= 0 && !cursor.isNull(bucketIdCol)) cursor.getLong(bucketIdCol) else null,
                    bucketName = if (bucketNameCol >= 0) cursor.getString(bucketNameCol) else null,
                )
            }
        }
        return items
    }

    private fun queryVideos(resolver: ContentResolver): List<MediaItem> {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.VideoColumns._ID,
            MediaStore.Video.VideoColumns.DATE_TAKEN,
            MediaStore.Video.VideoColumns.DATE_ADDED,
            MediaStore.Video.VideoColumns.DURATION,
            MediaStore.Video.VideoColumns.WIDTH,
            MediaStore.Video.VideoColumns.HEIGHT,
            MediaStore.Video.VideoColumns.BUCKET_ID,
            MediaStore.Video.VideoColumns.BUCKET_DISPLAY_NAME,
        )
        val items = mutableListOf<MediaItem>()
        resolver.query(collection, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.VideoColumns._ID)
            val takenCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DATE_TAKEN)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DATE_ADDED)
            val durationCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
            val widthCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.WIDTH)
            val heightCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.HEIGHT)
            val bucketIdCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.BUCKET_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                items += MediaItem(
                    id = id,
                    contentUri = ContentUris.withAppendedId(collection, id).toString(),
                    isVideo = true,
                    dateTaken = if (takenCol >= 0 && !cursor.isNull(takenCol)) cursor.getLong(takenCol) else null,
                    dateAdded = cursor.getLong(addedCol),
                    durationMs = if (durationCol >= 0 && !cursor.isNull(durationCol)) cursor.getLong(durationCol) else 0L,
                    width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                    height = if (heightCol >= 0) cursor.getInt(heightCol) else 0,
                    bucketId = if (bucketIdCol >= 0 && !cursor.isNull(bucketIdCol)) cursor.getLong(bucketIdCol) else null,
                    bucketName = if (bucketNameCol >= 0) cursor.getString(bucketNameCol) else null,
                )
            }
        }
        return items
    }
}
