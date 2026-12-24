package com.sira.loupe.ui

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelsTest {

    @Test
    fun `count groups thousands without a unit`() {
        assertEquals("0", Labels.count(0, Locale.US))
        assertEquals("2,341", Labels.count(2341, Locale.US))
    }

    private val us = Locale.US

    @Test
    fun `singular for one`() {
        assertEquals("1 item", Labels.items(1, us))
        assertEquals("1 video", Labels.videos(1, us))
        assertEquals("1 album", Labels.albums(1, us))
    }

    @Test
    fun `plural for zero and many`() {
        assertEquals("0 items", Labels.items(0, us))
        assertEquals("0 videos", Labels.videos(0, us))
        assertEquals("96 videos", Labels.videos(96, us))
        assertEquals("6 albums", Labels.albums(6, us))
    }

    @Test
    fun `large counts use locale grouping`() {
        assertEquals("2,341 items", Labels.items(2341, us))
    }

    @Test
    fun `counter formats position and total`() {
        assertEquals("1 / 1", Labels.counter(1, 1, us))
        assertEquals("3 / 2,341", Labels.counter(3, 2341, us))
    }

    @Test
    fun `zoom badge shows factor above 1x`() {
        assertEquals("2.5×", Labels.zoomBadge(2.5f))
        assertEquals("6×", Labels.zoomBadge(6f))
        assertEquals("3.7×", Labels.zoomBadge(3.74f))
    }

    @Test
    fun `zoom badge hidden at 1x`() {
        assertEquals(null, Labels.zoomBadge(1f))
        assertEquals(null, Labels.zoomBadge(1.005f))
    }
}
