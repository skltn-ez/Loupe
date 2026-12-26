package com.sira.loupe.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Every color a screen uses. The viewer is black in all of them. */
@Immutable
data class Skin(
    val background: Color,
    /** Groups of rows, sheets and menus. */
    val card: Color,
    /** The square behind a row's icon, and unselected choices. */
    val tile: Color,
    /** Round buttons on the background. */
    val button: Color,
    val text: Color,
    val quiet: Color,
    /** A switch that is off. */
    val off: Color,
    /** The main button and the selected choice, with [onPrimary] on it. */
    val primary: Color,
    val onPrimary: Color,
    /** Switches that are on, with [knob] on it. */
    val accent: Color,
    val knob: Color,
    val isLight: Boolean,
) {
    /** The line around photos: clear on a photo in the page's own color, faint on others. */
    val photoEdge: Color get() = text.copy(alpha = if (isLight) 0.2f else 0.28f)

    /** Glass over scrolling content, like the tab bar: light or dark with the theme. */
    val glass: Color get() = if (isLight) off.copy(alpha = 0.66f) else card.copy(alpha = 0.74f)
    val glassRim: Color get() = Color.White.copy(alpha = if (isLight) 0.5f else 0.16f)
    val glassInk: Color get() = if (isLight) GlassInk else Color.White

    /** The selected choice on glass, with [glassInk] on it. */
    val glassSelected: Color get() = if (isLight) background else off
}

enum class ThemeMode(val label: String, val summary: String) {
    Light("Light", "light"),
    Dark("Dark", "dark"),
    Black("Black", "black"),
    MatchPhone("Match phone", "matches phone"),
}

/** The six color sets of the Appearance page. */
enum class ColorSet(
    val label: String,
    val note: String,
    private val light: Skin,
    private val dark: Skin,
) {
    Aurora(
        "Aurora", "The look it came with.",
        light(0xECEDF0, 0xFFFFFF, 0xECEDF0, 0xFFFFFF, 0x000000, 0x5C626B, 0xC6C9D0, 0x000000, 0x1F6BFF),
        dark(0x17181B, 0x232529, 0x33363B, 0x2B2D32, 0xA9ACB3, 0x4A4D54, 0xFFFFFF, 0x5C95FF),
    ),
    Sand(
        "Sand", "Warm brown and amber.",
        light(0xF4ECE1, 0xFFFFFF, 0xF4ECE1, 0xFFFFFF, 0x1B1206, 0x6E6150, 0xD3C5B0, 0x43321A, 0x9E5701),
        dark(0x1B1712, 0x28221B, 0x3A3228, 0x312A21, 0xB8AC9A, 0x554A3C, 0xF4ECE1, 0xE0A04A),
    ),
    Lagoon(
        "Lagoon", "Deep teal.",
        light(0xE0F1F3, 0xFFFFFF, 0xE0F1F3, 0xFFFFFF, 0x02171A, 0x4F696C, 0xB3D0D4, 0x033D43, 0x037A84),
        dark(0x0E1A1C, 0x17282B, 0x243B3F, 0x1D3135, 0x9DB5B8, 0x36545A, 0xE0F1F3, 0x35B8C4),
    ),
    Plum(
        "Plum", "Dark plum and violet.",
        light(0xF0EAF7, 0xFFFFFF, 0xF0EAF7, 0xFFFFFF, 0x17101E, 0x6A6175, 0xCFC2DF, 0x42255E, 0x7F47C7),
        dark(0x19151F, 0x262030, 0x383046, 0x2E273A, 0xB2A9BF, 0x52476A, 0xF0EAF7, 0xB288F0),
    ),
    Rose(
        "Rose", "Wine red and pink.",
        light(0xF8E9EC, 0xFFFFFF, 0xF8E9EC, 0xFFFFFF, 0x1E0E12, 0x756065, 0xE0C3CA, 0x591D2F, 0xBD245D),
        dark(0x1D1417, 0x2B1E23, 0x3F2C33, 0x35252B, 0xBDA9AF, 0x5E434C, 0xF8E9EC, 0xF0709A),
    ),
    Ink(
        "Ink", "Black, white and one blue.",
        light(0xFFFFFF, 0xF1F1F1, 0xE2E2E2, 0xF1F1F1, 0x000000, 0x474747, 0xC4C4C4, 0x000000, 0x0B4FD6),
        dark(0x111111, 0x1F1F1F, 0x333333, 0x292929, 0xB5B5B5, 0x4D4D4D, 0xFFFFFF, 0x5B8DF5),
    );

    fun skin(mode: ThemeMode, phoneIsDark: Boolean): Skin = when (mode) {
        ThemeMode.Light -> light
        ThemeMode.Dark -> dark
        // The dark set, one step darker.
        ThemeMode.Black -> dark.copy(
            background = Color.Black,
            card = dark.background,
            button = dark.card,
        )
        ThemeMode.MatchPhone -> if (phoneIsDark) dark else light
    }
}

private fun rgb(value: Int) = Color(0xFF000000.toInt() or value)

private fun light(
    background: Int, card: Int, tile: Int, button: Int, text: Int,
    quiet: Int, off: Int, primary: Int, accent: Int,
) = Skin(
    background = rgb(background),
    card = rgb(card),
    tile = rgb(tile),
    button = rgb(button),
    text = rgb(text),
    quiet = rgb(quiet),
    off = rgb(off),
    primary = rgb(primary),
    onPrimary = Color.White,
    accent = rgb(accent),
    knob = Color.White,
    isLight = true,
)

private fun dark(
    background: Int, card: Int, tile: Int, button: Int,
    quiet: Int, off: Int, primary: Int, accent: Int,
) = Skin(
    background = rgb(background),
    card = rgb(card),
    tile = rgb(tile),
    button = rgb(button),
    text = Color.White,
    quiet = rgb(quiet),
    off = rgb(off),
    primary = rgb(primary),
    onPrimary = rgb(background),
    accent = rgb(accent),
    knob = rgb(background),
    isLight = false,
)

/** Text and icons on anything light. */
val GlassInk = Color(0xFF0B0C0E)
