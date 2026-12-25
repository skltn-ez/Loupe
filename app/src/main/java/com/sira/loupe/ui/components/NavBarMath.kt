package com.sira.loupe.ui.components

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure layout/gesture math for the floating nav bar.
 * See docs/reference/NAVBAR-ANIMATION.md (Classic style, adapted to 3 tabs).
 */
object NavBarMath {

    const val TAB_COUNT = 3
    const val PAD_DP = 4f
    const val HEIGHT_NORMAL_DP = 58f
    const val HEIGHT_COMPACT_DP = 48f
    const val MIN_SLOT_DP = 56f
    const val MAX_SLOT_DP = 88f

    /** Side margins, the bar's own padding, and the back-to-top button with its gap. */
    const val SIDE_RESERVE_DP = 32f + 8f + 66f
    const val TOP_BUTTON_GAP_DP = 8f

    // ---- layout ----

    fun slotForScreenWidth(screenWidthDp: Float, tabCount: Int = TAB_COUNT): Float =
        ((screenWidthDp - SIDE_RESERVE_DP) / tabCount).coerceIn(MIN_SLOT_DP, MAX_SLOT_DP)

    fun barWidthDp(slot: Float, tabCount: Int = TAB_COUNT): Float =
        slot * tabCount + 2 * PAD_DP

    fun barHeightDp(fold: Float): Float {
        val f = fold.coerceIn(0f, 1f)
        return HEIGHT_NORMAL_DP + (HEIGHT_COMPACT_DP - HEIGHT_NORMAL_DP) * f
    }

    /** Compact fold scales slots 1 -> 0.86. */
    fun compactSlotScale(fold: Float): Float = 1f - 0.14f * fold.coerceIn(0f, 1f)

    /**
     * How far the bar moves left of the middle to make room for the back-to-top button, so
     * that both stay centered as one group. [shown] runs from 0 to 1.
     */
    fun barShiftDp(barHeight: Float, shown: Float): Float =
        (barHeight + TOP_BUTTON_GAP_DP) * shown / 2f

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
