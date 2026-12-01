package com.sira.loupe.data.favorites

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class LoupeDatabase : RoomDatabase() {
    abstract fun favoritesDao(): FavoritesDao
}
