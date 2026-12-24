package com.sira.loupe.ui.components

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftBlurTest {

    @Test
    fun `a flat color stays the same, edges included`() {
        val flat = IntArray(7 * 4) { 0xFF336699.toInt() }
        assertArrayEquals(flat, SoftBlur.blur(flat, 7, 4, 5))
    }

    @Test
    fun `a dot spreads evenly in every direction`() {
        val size = 21
        val dot = IntArray(size * size) { 0xFF000000.toInt() }
        dot[10 * size + 10] = 0xFFFFFFFF.toInt()
        val blurred = SoftBlur.blur(dot, size, size, 1)
        fun red(x: Int, y: Int) = blurred[y * size + x] shr 16 and 0xFF
        assertTrue(red(10, 10) in 1..254)
        assertTrue(red(10, 10) > red(11, 10))
        assertEquals(red(8, 10), red(12, 10))
        assertEquals(red(10, 8), red(10, 12))
        assertEquals(red(8, 10), red(10, 8))
        assertEquals(0, red(0, 0))
    }
}
