package com.sira.loupe.ui.viewer

/**
 * Decides when player controls auto-hide: after [timeoutMs] of no interaction
 * while playing. Never hides while paused or scrubbing.
 */
class ControlsAutoHide(private val timeoutMs: Long = 3_000L) {

    private var lastInteractionMs = -1L

    fun onInteraction(nowMs: Long) {
        lastInteractionMs = nowMs
    }

    fun shouldHide(nowMs: Long, isPlaying: Boolean, isScrubbing: Boolean): Boolean {
        if (!isPlaying || isScrubbing) return false
        if (lastInteractionMs < 0) {
            lastInteractionMs = nowMs
            return false
        }
        return nowMs - lastInteractionMs >= timeoutMs
    }
}
