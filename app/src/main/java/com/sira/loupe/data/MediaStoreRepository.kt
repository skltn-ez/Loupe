package com.sira.loupe.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import com.sira.loupe.data.favorites.FavoritesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class MediaStoreRepository(
    private val context: Context,
    private val favorites: FavoritesStore,
) : MediaRepository {

    override val favoriteKeys: Flow<Set<Long>> get() = favorites.keys

    override suspend fun loadAlbums(): List<Album> = withContext(Dispatchers.IO) {
        val library = queryLibrary()
        val recent = MediaGrouper.recentAlbum(library).takeIf { it.items.isNotEmpty() }
        listOfNotNull(recent) +
            MediaGrouper.groupIntoAlbums(library, favoritesAlbum(library))
    }

    override suspend fun loadAlbum(albumId: Long): Album? = withContext(Dispatchers.IO) {
        when (albumId) {
            Album.FAVORITES_ID -> favoritesAlbum(queryLibrary())
            Album.RECENT_ID -> MediaGrouper.recentAlbum(queryLibrary())
            else -> loadAlbums().firstOrNull { it.id == albumId }
        }
    }

    override suspend fun loadAllMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        queryLibrary()
    }

    override suspend fun findMedia(link: MediaLink): MediaItem? = withContext(Dispatchers.IO) {
        val onlyThis = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.MediaColumns._ID} = ?")
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(link.id.toString()))
        }
        val resolver = context.contentResolver
        val found = if (link.isVideo) {
            queryVideos(resolver, onlyThis)
        } else {
            queryImages(resolver, onlyThis)
        }
        found?.firstOrNull()
    }

    override suspend fun loadTrash(): List<MediaItem> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val onlyTrashed = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }
        TrashInfo.sort(
            queryImages(resolver, onlyTrashed).orEmpty() +
                queryVideos(resolver, onlyTrashed).orEmpty(),
        )
    }

    override suspend fun setFavorites(items: List<MediaItem>, favorite: Boolean) =
        withContext(Dispatchers.IO) {
            favorites.setFavorites(items, favorite)
        }

    override suspend fun move(items: List<MediaItem>, to: FolderPlace): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, to.path)
            }
            val moved = mutableListOf<MediaItem>()
            for (item in items) {
                ensureActive()
                if (!AlbumMove.canMove(item, to)) continue
                try {
                    if (resolver.update(Uri.parse(item.contentUri), values, null, null) >= 1) {
                        moved += item
                    }
                } catch (e: RuntimeException) {
                    // Whatever MediaStore has against one file, the others still move.
                    // Only the type is logged: the message may name the file.
                    Log.w("Loupe", "Could not move a file: ${e::class.simpleName}")
                }
            }
            moved
        }

    private suspend fun favoritesAlbum(library: List<MediaItem>): Album =
        Favorites.album(favorites.keysSnapshot(), library)

    /** Everything Loupe may see, newest first. Hearts follow their files on the way. */
    private suspend fun queryLibrary(): List<MediaItem> {
        val resolver = context.contentResolver
        val items = MediaGrouper.sortByNewest(
            queryImages(resolver).orEmpty() + queryVideos(resolver).orEmpty(),
        )
        favorites.follow(items)
        return items
    }

    private class FileColumns(cursor: Cursor) {
        private val name = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        private val size = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        private val modified = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)

        /** Null if Android doesn't know all of it. */
        fun read(cursor: Cursor, folder: Long?): FileDetails? {
            if (folder == null || listOf(name, size, modified).any(cursor::isNull)) return null
            return FileDetails(
                name = cursor.getString(name),
                size = cursor.getLong(size),
                modifiedAt = cursor.getLong(modified),
                folder = folder,
            )
        }
    }

    /** Where the file sits. Null if Android doesn't say. */
    private class PlaceColumns(cursor: Cursor) {
        private val volume = cursor.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)
        private val path = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)

        fun read(cursor: Cursor): FolderPlace? {
            if (volume < 0 || path < 0 || cursor.isNull(volume) || cursor.isNull(path)) return null
            val relative = cursor.getString(path)
            if (relative.isEmpty()) return null
            return FolderPlace(
                volume = cursor.getString(volume),
                path = if (relative.endsWith("/")) relative else "$relative/",
            )
        }
    }

    /** Null when storage isn't ready: right after a restart MediaStore throws instead. */
    private fun queryOrNull(
        resolver: ContentResolver,
        collection: Uri,
        projection: Array<String>,
        args: Bundle?,
    ): Cursor? = try {
        resolver.query(collection, projection, args, null)
    } catch (e: IllegalArgumentException) {
        Log.w("Loupe", "MediaStore is not ready", e)
        null
    }

    private fun queryImages(resolver: ContentResolver, args: Bundle? = null): List<MediaItem>? {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.ImageColumns._ID,
            MediaStore.Images.ImageColumns.DATE_TAKEN,
            MediaStore.Images.ImageColumns.DATE_ADDED,
            MediaStore.Images.ImageColumns.WIDTH,
            MediaStore.Images.ImageColumns.HEIGHT,
            MediaStore.Images.ImageColumns.ORIENTATION,
            MediaStore.Images.ImageColumns.BUCKET_ID,
            MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_EXPIRES,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        val items = mutableListOf<MediaItem>()
        val result = queryOrNull(resolver, collection, projection, args) ?: return null
        result.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.ImageColumns._ID)
            val takenCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.DATE_TAKEN)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.ImageColumns.DATE_ADDED)
            val widthCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.WIDTH)
            val heightCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.HEIGHT)
            val orientationCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.ORIENTATION)
            val bucketIdCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndex(MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME)
            val expiresCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)
            val file = FileColumns(cursor)
            val places = PlaceColumns(cursor)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val (width, height) = MediaGrouper.shownSize(
                    width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                    height = if (heightCol >= 0) cursor.getInt(heightCol) else 0,
                    orientation = if (orientationCol >= 0) cursor.getInt(orientationCol) else 0,
                )
                val bucketId = if (bucketIdCol >= 0 && !cursor.isNull(bucketIdCol)) cursor.getLong(bucketIdCol) else null
                items += MediaItem(
                    id = id,
                    contentUri = ContentUris.withAppendedId(collection, id).toString(),
                    isVideo = false,
                    dateTaken = if (takenCol >= 0 && !cursor.isNull(takenCol)) cursor.getLong(takenCol) else null,
                    dateAdded = cursor.getLong(addedCol),
                    durationMs = 0L,
                    width = width,
                    height = height,
                    bucketId = bucketId,
                    bucketName = if (bucketNameCol >= 0) cursor.getString(bucketNameCol) else null,
                    expiresAt = if (expiresCol >= 0 && !cursor.isNull(expiresCol)) cursor.getLong(expiresCol) else null,
                    file = file.read(cursor, bucketId),
                    place = places.read(cursor),
                )
            }
        }
        return items
    }

    private fun queryVideos(resolver: ContentResolver, args: Bundle? = null): List<MediaItem>? {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.VideoColumns._ID,
            MediaStore.Video.VideoColumns.DATE_TAKEN,
            MediaStore.Video.VideoColumns.DATE_ADDED,
            MediaStore.Video.VideoColumns.DURATION,
            MediaStore.Video.VideoColumns.WIDTH,
            MediaStore.Video.VideoColumns.HEIGHT,
            MediaStore.Video.VideoColumns.ORIENTATION,
            MediaStore.Video.VideoColumns.BUCKET_ID,
            MediaStore.Video.VideoColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_EXPIRES,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        val items = mutableListOf<MediaItem>()
        val result = queryOrNull(resolver, collection, projection, args) ?: return null
        result.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.VideoColumns._ID)
            val takenCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DATE_TAKEN)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DATE_ADDED)
            val durationCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
            val widthCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.WIDTH)
            val heightCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.HEIGHT)
            val orientationCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.ORIENTATION)
            val bucketIdCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.BUCKET_DISPLAY_NAME)
            val expiresCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)
            val file = FileColumns(cursor)
            val places = PlaceColumns(cursor)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val (width, height) = MediaGrouper.shownSize(
                    width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                    height = if (heightCol >= 0) cursor.getInt(heightCol) else 0,
                    orientation = if (orientationCol >= 0) cursor.getInt(orientationCol) else 0,
                )
                val bucketId = if (bucketIdCol >= 0 && !cursor.isNull(bucketIdCol)) cursor.getLong(bucketIdCol) else null
                items += MediaItem(
                    id = id,
                    contentUri = ContentUris.withAppendedId(collection, id).toString(),
                    isVideo = true,
                    dateTaken = if (takenCol >= 0 && !cursor.isNull(takenCol)) cursor.getLong(takenCol) else null,
                    dateAdded = cursor.getLong(addedCol),
                    durationMs = if (durationCol >= 0 && !cursor.isNull(durationCol)) cursor.getLong(durationCol) else 0L,
                    width = width,
                    height = height,
                    bucketId = bucketId,
                    bucketName = if (bucketNameCol >= 0) cursor.getString(bucketNameCol) else null,
                    expiresAt = if (expiresCol >= 0 && !cursor.isNull(expiresCol)) cursor.getLong(expiresCol) else null,
                    file = file.read(cursor, bucketId),
                    place = places.read(cursor),
                )
            }
        }
        return items
    }
}
