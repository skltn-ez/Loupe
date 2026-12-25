package com.sira.loupe.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

/**
 * Fed by the active tab grid's nested-scroll deltas; drives the nav bar's
 * compact fold. Only user-input scrolls count — programmatic scrolls
 * (scrollToItem, state restore) arrive as [NestedScrollSource.SideEffect]
 * and are ignored.
 */
class NavScrollFeed {

    var compact by mutableStateOf(false)
        private set

    /** True while a tab shows its own controls where the nav bar floats. */
    var hidden by mutableStateOf(false)

    fun onScrollDelta(delta: Float, nearTop: Boolean) {
        compact = NavBarMath.nextCompact(compact, delta, nearTop)
    }

    fun connection(nearTop: () -> Boolean): NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput) {
                    // Scrolling down moves the content up, so its delta is negative.
                    onScrollDelta(-available.y, nearTop())
                }
                return Offset.Zero
            }
        }
}
