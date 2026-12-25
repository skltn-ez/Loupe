package com.sira.loupe

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import android.graphics.Color
import com.sira.loupe.ui.open.OpenedMediaScreen
import com.sira.loupe.ui.theme.LoupeTheme

/**
 * Shows one photo or video that another app asked Loupe to open. Lives in that app's
 * task, so going back returns there, and needs no media permission of its own.
 */
class OpenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only content the sender shared with us, never a path into Loupe's own files.
        val uri = intent.data?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
        if (uri == null) {
            finish()
            return
        }
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val settingsStore = (application as LoupeApp).settingsStore
        val isVideo = isVideo(intent, uri)
        setContent {
            val settings by settingsStore.settings.collectAsState()
            LoupeTheme(settings) {
                OpenedMediaScreen(uri = uri, isVideo = isVideo, onClose = ::finish)
            }
        }
    }

    private fun isVideo(intent: Intent, uri: Uri): Boolean {
        val type = intent.type ?: try {
            contentResolver.getType(uri)
        } catch (_: SecurityException) {
            null
        }
        return type?.startsWith("video/") == true
    }
}
