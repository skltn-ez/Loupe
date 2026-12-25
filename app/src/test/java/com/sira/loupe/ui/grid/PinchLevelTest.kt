package com.sira.loupe.ui.grid

import com.sira.loupe.settings.PhotoSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinchLevelTest {

    @Test
    fun `photos grow and shrink as much as the fingers do`() {
        for (start in listOf(0f, 0.4f, 1f, 1.5f, 2f)) {
            for (zoom in listOf(0.8f, 1f, 1.1f, 1.3f)) {
                val height = PinchLevel.rowHeight(start) * zoom
                val level = PinchLevel.after(start, zoom)
                if (level > -1f && level < 3f) {
                    assertEquals(height, PinchLevel.rowHeight(level), 0.01f)
                }
            }
        }
    }

    @Test
    fun `whole levels are the photo sizes`() {
        PhotoSize.entries.forEachIndexed { i, size ->
            assertEquals(size.rowHeight, PinchLevel.rowHeight(i.toFloat()), 0.001f)
            assertEquals(i.toFloat(), PinchLevel.after(i.toFloat(), 1f), 0.001f)
        }
    }

    @Test
    fun `settles on the next size after a third of the way, else goes back`() {
        assertEquals(1, PinchLevel.settle(start = 1, level = 1.2f))
        assertEquals(2, PinchLevel.settle(start = 1, level = 1.4f))
        assertEquals(1, PinchLevel.settle(start = 1, level = 0.8f))
        assertEquals(0, PinchLevel.settle(start = 1, level = 0.6f))
        assertEquals(2, PinchLevel.settle(start = 0, level = 1.4f))
        assertEquals(1, PinchLevel.settle(start = 0, level = 1.1f))
    }

    @Test
    fun `stops at both ends and only gives a little`() {
        assertEquals(0, PinchLevel.settle(start = 0, level = -1f))
        assertEquals(2, PinchLevel.settle(start = 2, level = 3f))
        assertEquals(3f, PinchLevel.after(2f, 100f), 0f)
        assertEquals(-1f, PinchLevel.after(0f, 0.01f), 0f)
        assertEquals(1f, PinchLevel.stretch(1.7f), 0f)
        assertTrue(PinchLevel.stretch(3f) in 1.02f..1.06f)
        assertTrue(PinchLevel.stretch(-1f) in 0.94f..0.98f)
    }
}
