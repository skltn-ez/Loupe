package com.sira.loupe.ui.viewer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlsAutoHideTest {

    @Test
    fun `hides 3s after last interaction while playing`() {
        val autoHide = ControlsAutoHide(timeoutMs = 3_000)
        // First poll seeds the timer.
        assertFalse(autoHide.shouldHide(1_000, isPlaying = true, isScrubbing = false))
        assertFalse(autoHide.shouldHide(3_999, isPlaying = true, isScrubbing = false))
        assertTrue(autoHide.shouldHide(4_000, isPlaying = true, isScrubbing = false))
    }

    @Test
    fun `never hides while paused`() {
        val autoHide = ControlsAutoHide(timeoutMs = 3_000)
        assertFalse(autoHide.shouldHide(0, isPlaying = false, isScrubbing = false))
        assertFalse(autoHide.shouldHide(60_000, isPlaying = false, isScrubbing = false))
    }

    @Test
    fun `never hides while scrubbing`() {
        val autoHide = ControlsAutoHide(timeoutMs = 3_000)
        assertFalse(autoHide.shouldHide(0, isPlaying = true, isScrubbing = true))
        assertFalse(autoHide.shouldHide(60_000, isPlaying = true, isScrubbing = true))
    }

    @Test
    fun `interaction resets the timer`() {
        val autoHide = ControlsAutoHide(timeoutMs = 3_000)
        assertFalse(autoHide.shouldHide(0, isPlaying = true, isScrubbing = false))
        autoHide.onInteraction(2_000)
        assertFalse(autoHide.shouldHide(4_999, isPlaying = true, isScrubbing = false))
        assertTrue(autoHide.shouldHide(5_000, isPlaying = true, isScrubbing = false))
    }

    @Test
    fun `timer only starts once playing`() {
        val autoHide = ControlsAutoHide(timeoutMs = 3_000)
        // Paused polls must not seed the timer.
        assertFalse(autoHide.shouldHide(0, isPlaying = false, isScrubbing = false))
        assertFalse(autoHide.shouldHide(10_000, isPlaying = true, isScrubbing = false))
        assertFalse(autoHide.shouldHide(12_999, isPlaying = true, isScrubbing = false))
        assertTrue(autoHide.shouldHide(13_000, isPlaying = true, isScrubbing = false))
    }
}
