package com.sira.loupe.data.favorites

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.sira.loupe.data.Favorites
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoritesDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE mediaId IN (:mediaIds)")
    suspend fun deleteAll(mediaIds: List<Long>)

    @Query("SELECT mediaId FROM favorites")
    fun observeKeys(): Flow<List<Long>>

    @Query("SELECT mediaId FROM favorites")
    suspend fun keysSnapshot(): List<Long>

    @Query("SELECT * FROM favorites")
    suspend fun all(): List<FavoriteEntity>

    /** Leaves out hearts that were changed or taken away since [changes] were worked out. */
    @Transaction
    suspend fun apply(changes: List<Favorites.Change>) {
        val now = all().toSet()
        val current = changes.filter { it.from in now }
        deleteAll(current.map { it.from.mediaId })
        upsertAll(current.mapNotNull { it.to })
    }
}
