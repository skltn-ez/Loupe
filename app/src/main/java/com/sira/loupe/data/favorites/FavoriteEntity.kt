package com.sira.loupe.data.favorites

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sira.loupe.data.FileDetails

@Entity(tableName = "favorites")
data class FavoriteEntity(
    /** [com.sira.loupe.data.Favorites.keyFor], which changes if Android builds its list anew. */
    @PrimaryKey val mediaId: Long,
    val addedAt: Long,
    /** To find the file again then. Null for hearts from before version 2. */
    @Embedded val file: FileDetails? = null,
)
