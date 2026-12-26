package com.sira.loupe.data.favorites

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteEntity::class],
    version = 2,
    exportSchema = true,
    // Version 2 adds the file details of each heart, empty at first.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class LoupeDatabase : RoomDatabase() {
    abstract fun favoritesDao(): FavoritesDao
}
