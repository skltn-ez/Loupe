package com.sira.loupe.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LoupeColorScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color.Black,
    background = GridBackground,
    onBackground = TextPrimary,
    surface = GridBackground,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF1C1C1C),
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF2C2C2C),
)

@Composable
fun LoupeTheme(content: @Composable () -> Unit) {
    // Loupe is dark-only by design.
    MaterialTheme(
        colorScheme = LoupeColorScheme,
        typography = androidx.compose.material3.Typography(),
        content = content,
    )
}
