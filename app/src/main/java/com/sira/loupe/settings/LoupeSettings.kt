package com.sira.loupe.settings

import com.sira.loupe.ui.viewer.ViewerRotation

enum class AccentChoice(val label: String, val argb: Long) {
    Blue("Blue", 0xFF7AA7FF),
    Green("Green", 0xFF8FD3B6),
    Orange("Orange", 0xFFF2B880),
}

/** Everything on the settings screen. The defaults are how Loupe behaved before it. */
data class LoupeSettings(
    val accent: AccentChoice = AccentChoice.Blue,
    val photosPerRow: Int = 3,
    val doubleTapZoom: Float = 2.5f,
    val rotation: ViewerRotation = ViewerRotation.Auto,
    val autoplay: Boolean = true,
    val startMuted: Boolean = false,
    val loop: Boolean = true,
) {
    companion object {
        val PHOTOS_PER_ROW = listOf(2, 3, 4, 5)
        val DOUBLE_TAP_ZOOMS = listOf(2f, 2.5f, 3f)
    }
}

/** Settings to and from stored key/value pairs. Missing or unknown values read as defaults. */
object SettingsCodec {
    private const val ACCENT = "accent"
    private const val PHOTOS_PER_ROW = "photosPerRow"
    private const val DOUBLE_TAP_ZOOM = "doubleTapZoom"
    private const val ROTATION = "rotation"
    private const val AUTOPLAY = "autoplay"
    private const val START_MUTED = "startMuted"
    private const val LOOP = "loop"

    fun encode(settings: LoupeSettings): Map<String, String> = mapOf(
        ACCENT to settings.accent.name,
        PHOTOS_PER_ROW to settings.photosPerRow.toString(),
        DOUBLE_TAP_ZOOM to settings.doubleTapZoom.toString(),
        ROTATION to settings.rotation.name,
        AUTOPLAY to settings.autoplay.toString(),
        START_MUTED to settings.startMuted.toString(),
        LOOP to settings.loop.toString(),
    )

    fun decode(stored: Map<String, *>): LoupeSettings {
        fun text(key: String) = stored[key] as? String
        val defaults = LoupeSettings()
        return LoupeSettings(
            accent = AccentChoice.entries.find { it.name == text(ACCENT) } ?: defaults.accent,
            photosPerRow = text(PHOTOS_PER_ROW)?.toIntOrNull()
                ?.takeIf { it in LoupeSettings.PHOTOS_PER_ROW } ?: defaults.photosPerRow,
            doubleTapZoom = text(DOUBLE_TAP_ZOOM)?.toFloatOrNull()
                ?.takeIf { it in LoupeSettings.DOUBLE_TAP_ZOOMS } ?: defaults.doubleTapZoom,
            rotation = ViewerRotation.entries.find { it.name == text(ROTATION) }
                ?: defaults.rotation,
            autoplay = text(AUTOPLAY)?.toBooleanStrictOrNull() ?: defaults.autoplay,
            startMuted = text(START_MUTED)?.toBooleanStrictOrNull() ?: defaults.startMuted,
            loop = text(LOOP)?.toBooleanStrictOrNull() ?: defaults.loop,
        )
    }
}
