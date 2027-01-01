package com.sira.loupe.settings

import com.sira.loupe.ui.theme.ColorSet
import com.sira.loupe.ui.theme.ThemeMode
import com.sira.loupe.ui.viewer.ViewerRotation
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsCodecTest {

    @Test
    fun `nothing stored reads as the defaults`() {
        assertEquals(LoupeSettings(), SettingsCodec.decode(emptyMap<String, Any>()))
    }

    @Test
    fun `every setting survives a save and load`() {
        val changed = LoupeSettings(
            colors = ColorSet.Plum,
            theme = ThemeMode.MatchPhone,
            photoSize = PhotoSize.Large,
            doubleTapZoom = 3f,
            rotation = ViewerRotation.Landscape,
            autoplay = false,
            startMuted = true,
            loop = false,
            miniEdge = 312.5f,
            hiddenAlbums = setOf(-1739773001L, 42L),
        )
        assertEquals(changed, SettingsCodec.decode(SettingsCodec.encode(changed)))
    }

    @Test
    fun `every offered choice survives a save and load`() {
        val choices = ColorSet.entries.map { LoupeSettings(colors = it) } +
            ThemeMode.entries.map { LoupeSettings(theme = it) } +
            PhotoSize.entries.map { LoupeSettings(photoSize = it) } +
            LoupeSettings.DOUBLE_TAP_ZOOMS.map { LoupeSettings(doubleTapZoom = it) } +
            ViewerRotation.entries.map { LoupeSettings(rotation = it) }
        choices.forEach { assertEquals(it, SettingsCodec.decode(SettingsCodec.encode(it))) }
    }

    @Test
    fun `values this version does not know fall back one by one`() {
        val stored = mapOf(
            "colors" to "Purple",
            "theme" to "light",
            "photoSize" to "3",
            "doubleTapZoom" to "NaN",
            "rotation" to 4,
            "miniEdge" to "NaN",
            "hiddenAlbums" to "x,",
            "autoplay" to "yes",
            "startMuted" to "true",
        )
        assertEquals(LoupeSettings(startMuted = true), SettingsCodec.decode(stored))
    }
}
