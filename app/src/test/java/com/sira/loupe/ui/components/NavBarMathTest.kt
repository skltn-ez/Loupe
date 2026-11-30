package com.sira.loupe.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class NavBarMathTest {

    @Test
    fun `slot clamps to max on wide screens`() {
        // 320/360/411dp all exceed the 78dp cap for 3 tabs.
        assertEquals(78f, NavBarMath.slotForScreenWidth(320f), 0.001f)
        assertEquals(78f, NavBarMath.slotForScreenWidth(360f), 0.001f)
        assertEquals(78f, NavBarMath.slotForScreenWidth(411f), 0.001f)
    }

    @Test
    fun `slot unclamped and min-clamped`() {
        // (240 - 42) / 3 = 66 -> inside range.
        assertEquals(66f, NavBarMath.slotForScreenWidth(240f), 0.001f)
        // (150 - 42) / 3 = 36 -> clamps to 52.
        assertEquals(52f, NavBarMath.slotForScreenWidth(150f), 0.001f)
    }

    @Test
    fun `bar width is slot*3 plus padding`() {
        assertEquals(244f, NavBarMath.barWidthDp(78f), 0.001f)
        assertEquals(208f, NavBarMath.barWidthDp(66f), 0.001f)
        assertEquals(166f, NavBarMath.barWidthDp(52f), 0.001f)
    }

    @Test
    fun `bar height folds 64 to 50`() {
        assertEquals(64f, NavBarMath.barHeightDp(0f), 0.001f)
        assertEquals(50f, NavBarMath.barHeightDp(1f), 0.001f)
        assertEquals(57f, NavBarMath.barHeightDp(0.5f), 0.001f)
    }

    @Test
    fun `compact slot scale and label opacity`() {
        assertEquals(1f, NavBarMath.compactSlotScale(0f), 0.001f)
        assertEquals(0.8f, NavBarMath.compactSlotScale(1f), 0.001f)
        assertEquals(1f, NavBarMath.labelOpacity(0f), 0.001f)
        assertEquals(0f, NavBarMath.labelOpacity(0.56f), 0.02f)
        assertEquals(0f, NavBarMath.labelOpacity(1f), 0.001f)
    }

    @Test
    fun `lens geometry rest pressed and max stretch`() {
        val slot = 66f
        // rest: width=slot, height=barHeight-10, center=pad+slot*0.5 for lens 0
        assertEquals(66f, NavBarMath.lensWidthDp(slot, stretch = 0f, press = 0f), 0.001f)
        assertEquals(54f, NavBarMath.lensHeightDp(64f, press = 0f), 0.001f)
        assertEquals(38f, NavBarMath.lensCenterXDp(5f, slot, lens = 0f), 0.001f)
        // pressed: +10% width, +6dp height
        assertEquals(66f * 1.1f, NavBarMath.lensWidthDp(slot, 0f, 1f), 0.001f)
        assertEquals(60f, NavBarMath.lensHeightDp(64f, press = 1f), 0.001f)
        // max stretch 0.28
        assertEquals(66f * 1.28f, NavBarMath.lensWidthDp(slot, 0.28f, 0f), 0.001f)
        assertEquals(0.28f, NavBarMath.stretchForVelocity(100f), 0.001f)
        assertEquals(0f, NavBarMath.stretchForVelocity(0f), 0.001f)
    }

    @Test
    fun `finger maps to clamped fractional lens and release rounds`() {
        val slot = 66f
        // bar content x=5 is left edge of first cell -> lens 0
        assertEquals(0f, NavBarMath.fingerToLens(5f, slot), 0.001f)
        // center of second cell: 5 + 66*1.5 = 104 -> lens 1
        assertEquals(1f, NavBarMath.fingerToLens(104f, slot), 0.001f)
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
