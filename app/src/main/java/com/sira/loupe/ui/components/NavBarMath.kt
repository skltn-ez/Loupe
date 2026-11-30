package com.sira.loupe.ui.components

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure layout/gesture math for the Classic floating nav bar.
 * See docs/reference/NAVBAR-ANIMATION.md (Classic style, adapted to 3 tabs).
 */
object NavBarMath {

    const val TAB_COUNT = 3
    const val PAD_DP = 5f
    const val HEIGHT_NORMAL_DP = 64f
    const val HEIGHT_COMPACT_DP = 50f
    const val MIN_SLOT_DP = 52f
    const val MAX_SLOT_DP = 78f
    const val SIDE_RESERVE_DP = 42f

    // ---- layout ----

    fun slotForScreenWidth(screenWidthDp: Float, tabCount: Int = TAB_COUNT): Float =
        ((screenWidthDp - SIDE_RESERVE_DP) / tabCount).coerceIn(MIN_SLOT_DP, MAX_SLOT_DP)

    fun barWidthDp(slot: Float, tabCount: Int = TAB_COUNT): Float =
        slot * tabCount + 2 * PAD_DP

    fun barHeightDp(fold: Float): Float {
        val f = fold.coerceIn(0f, 1f)
        return HEIGHT_NORMAL_DP + (HEIGHT_COMPACT_DP - HEIGHT_NORMAL_DP) * f
    }

    /** Compact fold scales slots 1 -> 0.8. */
    fun compactSlotScale(fold: Float): Float = 1f - 0.2f * fold.coerceIn(0f, 1f)

    fun labelOpacity(fold: Float): Float =
        (1f - fold.coerceIn(0f, 1f) * 1.8f).coerceIn(0f, 1f)

    /** Icon size lerps 21 -> 22 across the fold. */
    fun iconSizeDp(fold: Float): Float = 21f + fold.coerceIn(0f, 1f)

    // ---- lens geometry ----

    fun stretchForVelocity(velocity: Float): Float =
        (abs(velocity) / 14f).coerceIn(0f, 0.28f)

    fun lensWidthDp(slot: Float, stretch: Float, press: Float): Float =
        slot * (1f + stretch + 0.1f * press.coerceIn(0f, 1f))

    fun lensHeightDp(barHeight: Float, press: Float): Float =
        barHeight - 2 * PAD_DP + 6f * press.coerceIn(0f, 1f)

    fun lensCenterXDp(pad: Float, slot: Float, lens: Float): Float =
        pad + slot * (lens + 0.5f)

    // ---- gestures ----

    /** Finger x (relative to bar content, pad included) -> fractional lens. */
    fun fingerToLens(
        fingerX: Float,
        slot: Float,
        pad: Float = PAD_DP,
        tabCount: Int = TAB_COUNT,
    ): Float = ((fingerX - pad) / slot - 0.5f).coerceIn(0f, (tabCount - 1).toFloat())

    /** Lens position -> tab index committed on release. */
    fun lensTarget(lens: Float, tabCount: Int = TAB_COUNT): Int =
        lens.roundToInt().coerceIn(0, tabCount - 1)

    /** Proximity of item [index] to fractional [lens] position, 0..1. */
    fun nearFor(lens: Float, index: Int): Float =
        (1f - abs(lens - index)).coerceIn(0f, 1f)

    // ---- compact-on-scroll state machine ----

    /**
     * Fold decision per scroll delta: >4 down -> compact, <-4 up -> full,
     * near top -> always full, otherwise keep current state.
     */
    fun nextCompact(compact: Boolean, scrollDelta: Float, nearTop: Boolean): Boolean = when {
        nearTop -> false
        scrollDelta > 4f -> true
        scrollDelta < -4f -> false
        else -> compact
    }
}
