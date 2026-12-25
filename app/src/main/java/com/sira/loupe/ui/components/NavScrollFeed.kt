package com.sira.loupe.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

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

    /** The tab on screen, for the back-to-top button. */
    var page by mutableStateOf<TabPage?>(null)

    /** What the nav bar's glass blurs: the last tab shown, also while it fades out. */
    var frost by mutableStateOf<FrostState?>(null)
        internal set

    /** Unfolds the bar, e.g. when the list jumps back up. */
    fun unfold() {
        compact = false
    }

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

/** What the nav bar needs from the tab on screen. */
class TabPage(private val far: State<Boolean>, val scrollToTop: suspend () -> Unit) {
    /** Scrolled down about half a screen or more. */
    val isFarDown: Boolean get() = far.value
}

private val FarDown = 420.dp

/** Tells the nav bar about this tab while it is on screen. [scrolled] is in pixels. */
@Composable
fun NavScrollFeed.ReportPage(
    frost: FrostState,
    scrolled: () -> Float,
    scrollToTop: suspend () -> Unit,
) {
    val distance = with(LocalDensity.current) { FarDown.toPx() }
    val currentScrolled by rememberUpdatedState(scrolled)
    val currentScrollToTop by rememberUpdatedState(scrollToTop)
    DisposableEffect(this, distance, frost) {
        val shown = TabPage(derivedStateOf { currentScrolled() > distance }) { currentScrollToTop() }
        page = shown
        this@ReportPage.frost = frost
        onDispose { if (page === shown) page = null }
    }
}
