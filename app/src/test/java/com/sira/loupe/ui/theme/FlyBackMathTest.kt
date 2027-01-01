package com.sira.loupe.ui.theme

import com.sira.loupe.ui.viewer.frame.Box4
import org.junit.Assert.assertEquals
import org.junit.Test

class FlyBackMathTest {

    private val page = Box4(0f, 0f, 300f, 600f)
    private val photo = Box4(0f, 200f, 300f, 200f)
    private val tile = Box4(200f, 400f, 100f, 100f)

    @Test
    fun `starts exactly where it was`() {
        val look = FlyBackMath.look(page, photo, tile, 0f)
        assertEquals(FlyBackMath.Look(1f, 0f, 0f, page), look)
    }

    @Test
    fun `ends covering its tile, centered, with the tile as its window`() {
        val look = FlyBackMath.look(page, photo, tile, 1f)
        assertEquals(tile, look.window)
        assertEquals(tile.height, photo.height * look.scale, 0.01f)
        assertEquals(tile.centerX, photo.centerX * look.scale + look.x, 0.01f)
        assertEquals(tile.centerY, photo.centerY * look.scale + look.y, 0.01f)
    }

    @Test
    fun `a tile found late still gets the whole way`() {
        assertEquals(0f, FlyBackMath.share(0.1f, from = 0.1f), 0f)
        assertEquals(1f, FlyBackMath.share(1f, from = 0.1f), 0f)
        assertEquals(0f, FlyBackMath.share(0.05f, from = 0.1f), 0f)
    }

    @Test
    fun `fades between its two ends`() {
        assertEquals(1f, FlyBackMath.fade(0.2f, 0.4f, 1f), 0f)
        assertEquals(0.5f, FlyBackMath.fade(0.7f, 0.4f, 1f), 0.001f)
        assertEquals(0f, FlyBackMath.fade(1f, 0.4f, 1f), 0f)
    }
}
