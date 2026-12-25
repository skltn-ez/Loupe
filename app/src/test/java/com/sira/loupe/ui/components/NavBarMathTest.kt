package com.sira.loupe.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class NavBarMathTest {

    @Test
    fun `slot fits the bar and the back-to-top button`() {
        assertEquals(88f, NavBarMath.slotForScreenWidth(411f), 0.001f)
        // (360 - 106) / 3
        assertEquals(84.667f, NavBarMath.slotForScreenWidth(360f), 0.001f)
        assertEquals(56f, NavBarMath.slotForScreenWidth(200f), 0.001f)
    }

    @Test
    fun `bar and button never leave the margins`() {
        for (width in listOf(320f, 360f, 390f, 411f, 800f)) {
            val bar = NavBarMath.barWidthDp(NavBarMath.slotForScreenWidth(width))
            val group = bar + NavBarMath.TOP_BUTTON_GAP_DP + NavBarMath.HEIGHT_NORMAL_DP
            assertEquals(true, group <= width - 32f + 0.01f)
        }
    }

    @Test
    fun `bar width is three slots plus padding`() {
        assertEquals(272f, NavBarMath.barWidthDp(88f), 0.001f)
    }

    @Test
    fun `bar folds from 58 to 48`() {
        assertEquals(58f, NavBarMath.barHeightDp(0f), 0.001f)
        assertEquals(48f, NavBarMath.barHeightDp(1f), 0.001f)
        assertEquals(1f, NavBarMath.compactSlotScale(0f), 0.001f)
        assertEquals(0.86f, NavBarMath.compactSlotScale(1f), 0.001f)
    }

    @Test
    fun `bar moves over by half of the button and its gap`() {
        assertEquals(0f, NavBarMath.barShiftDp(58f, shown = 0f), 0.001f)
        assertEquals(33f, NavBarMath.barShiftDp(58f, shown = 1f), 0.001f)
    }

    @Test
    fun `lens geometry rest pressed and max stretch`() {
        val slot = 66f
        // rest: width=slot, height=barHeight-8, center=pad+slot*0.5 for lens 0
        assertEquals(66f, NavBarMath.lensWidthDp(slot, stretch = 0f, press = 0f), 0.001f)
        assertEquals(56f, NavBarMath.lensHeightDp(64f, press = 0f), 0.001f)
        assertEquals(38f, NavBarMath.lensCenterXDp(5f, slot, lens = 0f), 0.001f)
        // pressed: +10% width, +6dp height
        assertEquals(66f * 1.1f, NavBarMath.lensWidthDp(slot, 0f, 1f), 0.001f)
        assertEquals(62f, NavBarMath.lensHeightDp(64f, press = 1f), 0.001f)
        // max stretch 0.28
        assertEquals(66f * 1.28f, NavBarMath.lensWidthDp(slot, 0.28f, 0f), 0.001f)
        assertEquals(0.28f, NavBarMath.stretchForVelocity(100f), 0.001f)
        assertEquals(0f, NavBarMath.stretchForVelocity(0f), 0.001f)
    }

    @Test
    fun `finger maps to clamped fractional lens and release rounds`() {
        val slot = 66f
        // bar content x=4 is left edge of first cell -> lens 0
        assertEquals(0f, NavBarMath.fingerToLens(4f, slot), 0.001f)
        // center of second cell: 4 + 66*1.5 = 103 -> lens 1
        assertEquals(1f, NavBarMath.fingerToLens(103f, slot), 0.001f)
        // far right clamps to 2
        assertEquals(2f, NavBarMath.fingerToLens(999f, slot), 0.001f)
        // far left clamps to 0
        assertEquals(0f, NavBarMath.fingerToLens(-50f, slot), 0.001f)
        // release rounding
        assertEquals(0, NavBarMath.lensTarget(0.4f))
        assertEquals(1, NavBarMath.lensTarget(0.5f))
        assertEquals(2, NavBarMath.lensTarget(1.6f))
        assertEquals(2, NavBarMath.lensTarget(9f))
    }

    @Test
    fun `near factor at distances`() {
        // lens exactly on item -> 1; half a slot away -> 0.5; one slot -> 0;
        // two slots -> clamped 0.
        assertEquals(1f, NavBarMath.nearFor(1f, 1), 0.001f)   // distance 0
        assertEquals(0.5f, NavBarMath.nearFor(1.5f, 1), 0.001f) // distance 0.5
        assertEquals(0f, NavBarMath.nearFor(2f, 0), 0.001f)    // distance 2 -> 0
        assertEquals(0f, NavBarMath.nearFor(0f, 2), 0.001f)    // distance 2 -> 0
    }

    @Test
    fun `compact state machine thresholds and near-top reset`() {
        // down past threshold -> compact
        assertEquals(true, NavBarMath.nextCompact(false, scrollDelta = 10f, nearTop = false))
        // up past threshold -> full
        assertEquals(false, NavBarMath.nextCompact(true, scrollDelta = -10f, nearTop = false))
        // small deltas keep state
        assertEquals(true, NavBarMath.nextCompact(true, scrollDelta = 2f, nearTop = false))
        assertEquals(false, NavBarMath.nextCompact(false, scrollDelta = -2f, nearTop = false))
        // boundary deltas keep state
        assertEquals(false, NavBarMath.nextCompact(false, scrollDelta = 4f, nearTop = false))
        assertEquals(true, NavBarMath.nextCompact(true, scrollDelta = -4f, nearTop = false))
        // near top always full
        assertEquals(false, NavBarMath.nextCompact(true, scrollDelta = 50f, nearTop = true))
    }
}
