package com.sira.loupe.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorSetTest {

    /** WCAG contrast, from 1 to 21. */
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun `light is light and the dark ones are dark`() {
        for (set in ColorSet.entries) {
            for (phoneIsDark in listOf(true, false)) {
                assertTrue(set.skin(ThemeMode.Light, phoneIsDark).isLight)
                assertFalse(set.skin(ThemeMode.Dark, phoneIsDark).isLight)
                assertFalse(set.skin(ThemeMode.Black, phoneIsDark).isLight)
            }
        }
    }

    @Test
    fun `black has a black background with cards that stand out`() {
        for (set in ColorSet.entries) {
            val skin = set.skin(ThemeMode.Black, phoneIsDark = true)
            assertEquals(Color.Black, skin.background)
            assertTrue(set.name, skin.card.luminance() > 0f)
        }
    }

    @Test
    fun `match phone follows the phone`() {
        for (set in ColorSet.entries) {
            assertEquals(
                set.skin(ThemeMode.Dark, phoneIsDark = true),
                set.skin(ThemeMode.MatchPhone, phoneIsDark = true),
            )
            assertEquals(
                set.skin(ThemeMode.Light, phoneIsDark = false),
                set.skin(ThemeMode.MatchPhone, phoneIsDark = false),
            )
        }
    }

    @Test
    fun `a photo in the page color still has an edge in every set and theme`() {
        for (set in ColorSet.entries) {
            for (mode in listOf(ThemeMode.Light, ThemeMode.Dark, ThemeMode.Black)) {
                val skin = set.skin(mode, phoneIsDark = false)
                val edge = skin.photoEdge.compositeOver(skin.background)
                assertTrue("$set $mode", contrast(edge, skin.background) >= 1.4f)
            }
        }
    }

    @Test
    fun `text can be read in every set and theme`() {
        for (set in ColorSet.entries) {
            for (mode in ThemeMode.entries) {
                for (phoneIsDark in listOf(true, false)) {
                    val skin = set.skin(mode, phoneIsDark)
                    val name = "$set $mode"
                    assertTrue("$name text", contrast(skin.text, skin.background) >= 4.5f)
                    assertTrue("$name quiet", contrast(skin.quiet, skin.background) >= 4.5f)
                    assertTrue("$name button", contrast(skin.onPrimary, skin.primary) >= 4.5f)
                }
            }
        }
    }

    @Test
    fun `text on glass can be read over any photo`() {
        for (set in ColorSet.entries) {
            for (mode in listOf(ThemeMode.Light, ThemeMode.Dark, ThemeMode.Black)) {
                val skin = set.skin(mode, phoneIsDark = false)
                val behind = listOf(Color.Black, Color.White, skin.background)
                val fills = behind.map { skin.glass.compositeOver(it) } + skin.glassSelected
                for (fill in fills) {
                    assertTrue("$set $mode $fill", contrast(skin.glassInk, fill) >= 4.5f)
                }
            }
        }
    }
}
