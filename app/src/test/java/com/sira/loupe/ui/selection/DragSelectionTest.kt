package com.sira.loupe.ui.selection

import org.junit.Assert.assertEquals
import org.junit.Test

class DragSelectionTest {

    // Position 3 is a day header.
    private val keyAt = { position: Int -> if (position == 3) null else position * 10L }

    @Test
    fun `picks everything between the first item and the finger`() {
        assertEquals(setOf(10L, 20L, 40L), DragSelection.select(emptySet(), 1, 4, keyAt))
    }

    @Test
    fun `works upwards too`() {
        assertEquals(setOf(10L, 20L, 40L), DragSelection.select(emptySet(), 4, 1, keyAt))
    }

    @Test
    fun `dragging back lets go but keeps earlier picks`() {
        val before = setOf(50L)
        val far = DragSelection.select(before, 1, 6, keyAt)
        assertEquals(setOf(10L, 20L, 40L, 50L, 60L), far)
        assertEquals(setOf(10L, 50L), DragSelection.select(before, 1, 1, keyAt))
    }

    @Test
    fun `scrolls only near the edges`() {
        fun speed(y: Float) = DragSelection.scrollSpeed(y, top = 100f, bottom = 900f, edge = 50f)
        assertEquals(0f, speed(500f), 0f)
        assertEquals(-0.5f, speed(125f), 0.001f)
        assertEquals(-1f, speed(0f), 0f)
        assertEquals(0.5f, speed(875f), 0.001f)
        assertEquals(1f, speed(1000f), 0f)
    }
}
