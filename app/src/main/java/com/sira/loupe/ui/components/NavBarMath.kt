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
    const val HEIGHT_DP = 58f
    const val MIN_SLOT_DP = 56f
    const val MAX_SLOT_DP = 88f

    /** What the tabs leave free of a narrow screen's width, the bar's own padding included. */
    const val SIDE_RESERVE_DP = 106f

    /** The back-to-top button floats this far above the bar. */
    const val TOP_BUTTON_GAP_DP = 8f
    const val TOP_BUTTON_WIDTH_DP = 45f
    const val TOP_BUTTON_HEIGHT_DP = 31f

    /** The bar's size while the tab under it scrolls. */
    const val SCROLL_SCALE = 0.9f

    /** Stays small this long after a scroll, so quick flicks in a row don't make it pump. */
    const val GROW_BACK_DELAY_MS = 150L

    // ---- layout ----

    fun slotForScreenWidth(screenWidthDp: Float, tabCount: Int = TAB_COUNT): Float =
        ((screenWidthDp - SIDE_RESERVE_DP) / tabCount).coerceIn(MIN_SLOT_DP, MAX_SLOT_DP)

    fun barWidthDp(slot: Float, tabCount: Int = TAB_COUNT): Float =
        slot * tabCount + 2 * PAD_DP

    /** How far the bar's top edge comes down when it shrinks around its middle. */
    fun topEdgeDropDp(scale: Float, barHeight: Float = HEIGHT_DP): Float =
        barHeight * (1f - scale) / 2f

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
}
