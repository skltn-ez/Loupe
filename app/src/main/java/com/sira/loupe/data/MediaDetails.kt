package com.sira.loupe.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the grid doesn't need to know about a file; null where it can't be read. */
data class FileFacts(val name: String?, val sizeBytes: Long?)

/** Works for the phone's library and for files opened from other apps. */
suspend fun loadFileFacts(context: Context, contentUri: String): FileFacts =
    withContext(Dispatchers.IO) {
        // Other apps' providers can throw anything here.
        runCatching {
            context.contentResolver.query(
                Uri.parse(contentUri),
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val size = cursor.getColumnIndex(OpenableColumns.SIZE)
                FileFacts(
                    name = if (name >= 0) cursor.getString(name) else null,
                    sizeBytes = if (size >= 0 && !cursor.isNull(size)) cursor.getLong(size) else null,
                )
            }
        }.getOrNull() ?: FileFacts(null, null)
    }
