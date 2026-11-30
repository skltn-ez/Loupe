package com.sira.loupe

import android.app.Application
import com.sira.loupe.data.MediaRepository
import com.sira.loupe.data.MediaStoreRepository

class LoupeApp : Application() {
    val repository: MediaRepository by lazy { MediaStoreRepository(this) }
}
