package com.sira.loupe

import android.app.PictureInPictureUiState
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.graphics.Color
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import com.sira.loupe.ui.LoupeRoot
import com.sira.loupe.ui.theme.LoupeTheme

class MainActivity : ComponentActivity() {
    /** The window is shrinking to a floating video, so buttons should already go. */
    private var isStartingToFloat by mutableStateOf(false)

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    override fun onPictureInPictureUiStateChanged(pipState: PictureInPictureUiState) {
        super.onPictureInPictureUiStateChanged(pipState)
        isStartingToFloat = pipState.isTransitioningToPip
    }

    override fun onResume() {
        super.onResume()
        isStartingToFloat = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // LoupeRoot sets the bar icons to suit the theme.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val settingsStore = (application as LoupeApp).settingsStore
        val phoneIsDark = resources.configuration.isNightModeActive
        val skin = settingsStore.settings.value.run { colors.skin(theme, phoneIsDark) }
        // Shown until the first frame.
        window.setBackgroundDrawable(skin.background.toArgb().toDrawable())
        setContent {
            val settings by settingsStore.settings.collectAsState()
            LoupeTheme(settings) {
                LoupeRoot(isStartingToFloat = isStartingToFloat)
            }
        }
    }
}
