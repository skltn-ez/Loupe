package com.sira.loupe

import android.app.Application
import androidx.room.Room
import com.sira.loupe.data.MediaRepository
import com.sira.loupe.data.MediaStoreRepository
import com.sira.loupe.data.favorites.FavoritesStore
import com.sira.loupe.data.favorites.LoupeDatabase
import com.sira.loupe.settings.SettingsStore

class LoupeApp : Application() {

    private val database by lazy {
        Room.databaseBuilder(applicationContext, LoupeDatabase::class.java, "loupe.db").build()
    }

    val favoritesStore: FavoritesStore by lazy { FavoritesStore(database.favoritesDao()) }

    val settingsStore: SettingsStore by lazy {
        SettingsStore(getSharedPreferences("settings", MODE_PRIVATE))
    }

    val repository: MediaRepository by lazy {
        MediaStoreRepository(this, favoritesStore)
    }
}
