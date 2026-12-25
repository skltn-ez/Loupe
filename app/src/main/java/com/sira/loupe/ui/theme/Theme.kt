package com.sira.loupe.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.sira.loupe.settings.LoupeSettings

val LocalSettings = compositionLocalOf { LoupeSettings() }
val LocalSkin = compositionLocalOf { ColorSet.Aurora.skin(ThemeMode.Black, phoneIsDark = true) }

@Composable
fun LoupeTheme(settings: LoupeSettings, content: @Composable () -> Unit) {
    val skin = settings.colors.skin(settings.theme, isSystemInDarkTheme())
    val scheme = if (skin.isLight) lightColorScheme() else darkColorScheme()
    CompositionLocalProvider(LocalSettings provides settings, LocalSkin provides skin) {
        MaterialTheme(
            colorScheme = scheme.copy(
                primary = skin.primary,
                onPrimary = skin.onPrimary,
                background = skin.background,
                onBackground = skin.text,
                surface = skin.background,
                onSurface = skin.text,
                surfaceVariant = skin.card,
                onSurfaceVariant = skin.quiet,
            ),
            typography = LoupeTypography,
            content = content,
        )
    }
}
