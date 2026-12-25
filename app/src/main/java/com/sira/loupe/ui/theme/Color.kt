package com.sira.loupe.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

val GridBackground = Color(0xFF0E0E0E)

/** The accent picked in settings. */
val Accent: Color
    @Composable
    @ReadOnlyComposable
    get() = Color(LocalSettings.current.accent.argb)

/** Text and icons on a solid accent fill. */
val OnAccent = Color(0xFF0E0E0E)

/** Tint over the blur of a frosted pill. */
val GlassFill = Color(0x70181A20)

/** Small labels on thumbnails: no blur, so scrolling stays cheap. */
val GlassLabel = Color(0x8F181A20)

/** Pills on the already blurred backdrop, where a second blur would show nothing. */
val GlassOnBackdrop = Color.White.copy(alpha = 0.12f)

val TextPrimary = Color.White
val TextSecondary = Color.White.copy(alpha = 0.6f)
