package com.sira.loupe.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** What the tab on screen tells the nav bar. */
class NavScrollFeed {

    /** True while a tab shows its own controls where the nav bar floats. */
    var hidden by mutableStateOf(false)

    /** The tab on screen, for the back-to-top button. */
    var page by mutableStateOf<TabPage?>(null)

    /** What the nav bar's glass blurs: the last tab shown, also while it fades out. */
    var frost by mutableStateOf<FrostState?>(null)
        internal set
}

/** What the nav bar needs from the tab on screen. */
class TabPage(
    private val far: State<Boolean>,
    private val scrolling: State<Boolean>,
    val scrollToTop: suspend () -> Unit,
) {
    /** Scrolled down about half a screen or more. */
    val isFarDown: Boolean get() = far.value

    /** The list is moving, by finger or by itself. */
    val isScrolling: Boolean get() = scrolling.value
}

private val FarDown = 420.dp

/** Tells the nav bar about this tab while it is on screen. [scrolled] is in pixels. */
@Composable
fun NavScrollFeed.ReportPage(
    frost: FrostState,
    scrolled: () -> Float,
    isScrolling: () -> Boolean,
    scrollToTop: suspend () -> Unit,
) {
    val distance = with(LocalDensity.current) { FarDown.toPx() }
    val currentScrolled by rememberUpdatedState(scrolled)
    val currentIsScrolling by rememberUpdatedState(isScrolling)
    val currentScrollToTop by rememberUpdatedState(scrollToTop)
    DisposableEffect(this, distance, frost) {
        val shown = TabPage(
            far = derivedStateOf { currentScrolled() > distance },
            scrolling = derivedStateOf { currentIsScrolling() },
        ) { currentScrollToTop() }
        page = shown
        this@ReportPage.frost = frost
        onDispose { if (page === shown) page = null }
    }
}
