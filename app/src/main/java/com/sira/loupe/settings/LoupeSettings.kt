package com.sira.loupe.settings

import com.sira.loupe.ui.player.PlaybackMath
import com.sira.loupe.ui.theme.ColorSet
import com.sira.loupe.ui.theme.ThemeMode
import com.sira.loupe.ui.viewer.ViewerRotation

/** How big photos are in the grids: [rowHeight] is what a row of them aims for, in dp. */
enum class PhotoSize(val short: String, val label: String, val rowHeight: Float, val maxPerRow: Int) {
    Small("S", "Small", 105f, 6),
    Medium("M", "Medium", 180f, 6),
    Large("L", "Large", 235f, 2),
}

/** Everything on the settings screen. */
data class LoupeSettings(
    val colors: ColorSet = ColorSet.Aurora,
    val theme: ThemeMode = ThemeMode.Black,
    val photoSize: PhotoSize = PhotoSize.Medium,
    val doubleTapZoom: Float = 2.5f,
    val rotation: ViewerRotation = ViewerRotation.Auto,
    val autoplay: Boolean = true,
    val startMuted: Boolean = false,
    val loop: Boolean = true,
    /** Long edge of the miniplayer in dp, as last resized. Not on the settings screen. */
    val miniEdge: Float = PlaybackMath.MINI_EDGE,
    /** Ids of the albums left out of Pictures and Videos. */
    val hiddenAlbums: Set<Long> = emptySet(),
) {
    companion object {
        val DOUBLE_TAP_ZOOMS = listOf(1.5f, 2f, 2.5f, 3f)
    }
}

/** Settings to and from stored key/value pairs. Missing or unknown values read as defaults. */
object SettingsCodec {
    private const val COLORS = "colors"
    private const val THEME = "theme"
    private const val PHOTO_SIZE = "photoSize"
    private const val DOUBLE_TAP_ZOOM = "doubleTapZoom"
    private const val ROTATION = "rotation"
    private const val AUTOPLAY = "autoplay"
    private const val START_MUTED = "startMuted"
    private const val LOOP = "loop"
    private const val MINI_EDGE = "miniEdge"
    private const val HIDDEN_ALBUMS = "hiddenAlbums"

    fun encode(settings: LoupeSettings): Map<String, String> = mapOf(
        COLORS to settings.colors.name,
        THEME to settings.theme.name,
        PHOTO_SIZE to settings.photoSize.name,
        DOUBLE_TAP_ZOOM to settings.doubleTapZoom.toString(),
        ROTATION to settings.rotation.name,
        AUTOPLAY to settings.autoplay.toString(),
        START_MUTED to settings.startMuted.toString(),
        LOOP to settings.loop.toString(),
        MINI_EDGE to settings.miniEdge.toString(),
        HIDDEN_ALBUMS to settings.hiddenAlbums.joinToString(","),
    )

    fun decode(stored: Map<String, *>): LoupeSettings {
        fun text(key: String) = stored[key] as? String
        val defaults = LoupeSettings()
        return LoupeSettings(
            colors = ColorSet.entries.find { it.name == text(COLORS) } ?: defaults.colors,
            theme = ThemeMode.entries.find { it.name == text(THEME) } ?: defaults.theme,
            photoSize = PhotoSize.entries.find { it.name == text(PHOTO_SIZE) }
                ?: defaults.photoSize,
            doubleTapZoom = text(DOUBLE_TAP_ZOOM)?.toFloatOrNull()
                ?.takeIf { it in LoupeSettings.DOUBLE_TAP_ZOOMS } ?: defaults.doubleTapZoom,
            rotation = ViewerRotation.entries.find { it.name == text(ROTATION) }
                ?: defaults.rotation,
            autoplay = text(AUTOPLAY)?.toBooleanStrictOrNull() ?: defaults.autoplay,
            startMuted = text(START_MUTED)?.toBooleanStrictOrNull() ?: defaults.startMuted,
            loop = text(LOOP)?.toBooleanStrictOrNull() ?: defaults.loop,
            miniEdge = text(MINI_EDGE)?.toFloatOrNull()
                ?.takeIf { it in 1f..10_000f } ?: defaults.miniEdge,
            hiddenAlbums = text(HIDDEN_ALBUMS)?.split(",")
                ?.mapNotNullTo(HashSet()) { it.toLongOrNull() } ?: defaults.hiddenAlbums,
        )
    }
}
