package com.sira.loupe.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.GrowOrigins
import org.junit.Assert.assertEquals
import org.junit.Test

class GrowOriginTest {

    private val screen = Size(300f, 600f)

    /** Center of the page once it is scaled around the origin. */
    private fun startCenter(from: GrowOrigin): Pair<Float, Float> {
        val x = from.origin.pivotFractionX * screen.width
        val y = from.origin.pivotFractionY * screen.height
        return (x + (screen.width / 2 - x) * from.scale) to
            (y + (screen.height / 2 - y) * from.scale)
    }

    @Test
    fun `page starts centered on the cell and as wide`() {
        val cell = Rect(200f, 400f, 300f, 500f)
        val from = GrowOrigin.over(cell, screen)
        assertEquals(1f / 3f, from.scale, 0.001f)
        val (x, y) = startCenter(from)
        assertEquals(cell.center.x, x, 0.01f)
        assertEquals(cell.center.y, y, 0.01f)
    }

    @Test
    fun `full width and empty bounds stay usable`() {
        assertEquals(0.9f, GrowOrigin.over(Rect(0f, 0f, 300f, 600f), screen).scale, 0f)
        assertEquals(GrowOrigin.Center, GrowOrigin.over(Rect.Zero, screen))
        assertEquals(GrowOrigin.Center, GrowOrigin.over(Rect(0f, 0f, 9f, 9f), Size.Zero))
    }

    @Test
    fun `viewer returns to the tapped tile only while that item is shown`() {
        val tile = Rect(0f, 0f, 100f, 100f)
        val origins = GrowOrigins()
        origins.openViewer(7L, GrowOrigin.over(tile, screen).copy(tile = tile))
        assertEquals(tile, origins.viewedTile)
        origins.onViewed(8L)
        assertEquals(null, origins.viewedTile)
        origins.onViewed(7L)
        assertEquals(tile, origins.viewedTile)
    }

    @Test
    fun `the grid's list is handed over once, to its own viewer`() {
        val origins = GrowOrigins()
        origins.handOver("all", emptyList())
        assertEquals(null, origins.takeItems("videos"))
        origins.handOver("all", emptyList())
        assertEquals(emptyList<Any>(), origins.takeItems("all"))
        assertEquals(null, origins.takeItems("all"))
    }
}
