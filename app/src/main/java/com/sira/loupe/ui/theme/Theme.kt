package com.sira.loupe.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.sira.loupe.settings.LoupeSettings

val LocalSettings = compositionLocalOf { LoupeSettings() }

@Composable
fun LoupeTheme(settings: LoupeSettings, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSettings provides settings) {
        // Loupe is dark-only by design.
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Accent,
                onPrimary = OnAccent,
                background = GridBackground,
                onBackground = TextPrimary,
                surface = GridBackground,
                onSurface = TextPrimary,
                surfaceVariant = Color(0xFF1C1C1C),
                onSurfaceVariant = TextSecondary,
                outline = Color(0xFF2C2C2C),
            ),
            typography = Typography(),
            content = content,
        )
    }
}
