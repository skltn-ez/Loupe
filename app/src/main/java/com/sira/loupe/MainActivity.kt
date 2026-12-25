package com.sira.loupe

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.sira.loupe.ui.LoupeRoot
import com.sira.loupe.ui.theme.LoupeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark-only app: always light bar icons, even when the phone is in light mode.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val settingsStore = (application as LoupeApp).settingsStore
        setContent {
            val settings by settingsStore.settings.collectAsState()
            LoupeTheme(settings) {
                LoupeRoot()
            }
        }
    }
}
