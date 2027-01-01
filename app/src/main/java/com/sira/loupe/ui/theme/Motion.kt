package com.sira.loupe.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.IntOffset

/** Shared motion. All but [goBack] are springs, so an interrupted move carries on smoothly. */
object Motion {
    const val THUMBNAIL_FADE_MS = 120

    val pressDown = spring<Float>(dampingRatio = 0.9f, stiffness = 1800f)
    val pressRelease = spring<Float>(dampingRatio = 0.5f, stiffness = 900f)
    val heartPop = spring<Float>(dampingRatio = 0.42f, stiffness = 900f)
    val switch = spring<Float>(dampingRatio = 0.7f, stiffness = 700f)
    val doubleTapZoom = spring<Float>(dampingRatio = 0.88f, stiffness = 460f)
    val navLens = spring<Float>(dampingRatio = 0.73f, stiffness = 420f)
    val navShrink = spring<Float>(dampingRatio = 0.75f, stiffness = 380f, visibilityThreshold = 0.001f)
    val photoSize = spring<Float>(dampingRatio = 1f, stiffness = 480f, visibilityThreshold = 0.002f)
    val menu = spring<Float>(dampingRatio = 0.8f, stiffness = 700f)
    val sheet = spring<Float>(dampingRatio = 0.86f, stiffness = 520f)
    val topButton = spring<Float>(dampingRatio = 0.5f, stiffness = 420f)
    val topButtonExit = spring<Float>(dampingRatio = 1f, stiffness = 900f)
    val strip = spring<Float>(dampingRatio = 1f, stiffness = 260f, visibilityThreshold = 0.004f)
    val frame = spring<Float>(dampingRatio = 0.92f, stiffness = 420f)
    val open = spring<Float>(dampingRatio = 0.95f, stiffness = 380f, visibilityThreshold = 0.002f)
    val openDone = spring<Float>(dampingRatio = 1f, stiffness = 1100f)
    val cardAway = spring<Float>(dampingRatio = 1f, stiffness = 260f, visibilityThreshold = 60f)
    val cardBack = spring<Float>(dampingRatio = 0.82f, stiffness = 480f, visibilityThreshold = 0.002f)
    val cropControls = spring<Float>(dampingRatio = 1f, stiffness = 520f, visibilityThreshold = 0.002f)

    // Viewer controls.
    val fadeEnter: EnterTransition = fadeIn(spring(stiffness = 800f))
    val fadeExit: ExitTransition = fadeOut(spring(stiffness = 800f))

    private val controlSlide: FiniteAnimationSpec<IntOffset> = spring(
        stiffness = 800f,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )
    val controlsTopEnter: EnterTransition = slideInVertically(controlSlide) { -it / 4 }
    val controlsTopExit: ExitTransition = slideOutVertically(controlSlide) { -it / 4 }
    val controlsBottomEnter: EnterTransition = slideInVertically(controlSlide) { it / 8 }
    val controlsBottomExit: ExitTransition = slideOutVertically(controlSlide) { it / 8 }

    private val tabFade = spring<Float>(dampingRatio = 0.95f, stiffness = 700f)
    private val tabSlide: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.95f,
        stiffness = 700f,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )

    /** Tab content moves [shift] px the way the nav lens does. */
    fun tabEnter(shift: Int): EnterTransition =
        fadeIn(tabFade) + slideInHorizontally(tabSlide) { shift }

    fun tabExit(shift: Int): ExitTransition =
        fadeOut(tabFade) + slideOutHorizontally(tabSlide) { -shift }

    private const val GO_BACK_MS = 320
    private val GoBackEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    private val GoBackByHandEasing = CubicBezierEasing(0.3f, 0f, 0.5f, 1f)

    /**
     * Going back a page. Android's back gesture moves through this by time, so every part of it
     * takes equally long, without the slow end of a spring. [byGesture] starts gently, to stay
     * with the finger.
     */
    fun <T> goBack(byGesture: Boolean): FiniteAnimationSpec<T> =
        tween(GO_BACK_MS, easing = if (byGesture) GoBackByHandEasing else GoBackEasing)

    /** Over before the move is, so that two pages don't show through each other for long. */
    private val backFade = tween<Float>(GO_BACK_MS / 2)

    fun tabBackEnter(shift: Int, byGesture: Boolean): EnterTransition =
        fadeIn(backFade) + slideInHorizontally(goBack(byGesture)) { shift }

    fun tabBackExit(shift: Int, byGesture: Boolean): ExitTransition =
        fadeOut(backFade) + slideOutHorizontally(goBack(byGesture)) { -shift }

    /** The viewer waits unseen while the tapped picture grows over it. */
    val openEnter: EnterTransition = fadeIn(tween(durationMillis = 40, delayMillis = 240))

    /** A screen grows out of the thumbnail or cover that opened it. [FlyBack] takes it back. */
    fun growEnter(from: GrowOrigin): EnterTransition =
        fadeIn(spring(stiffness = 900f)) +
            scaleIn(spring(dampingRatio = 0.88f, stiffness = 520f), from.scale, from.origin)

    /** A screen that came from no tile fades back into the middle. */
    fun sinkExit(byGesture: Boolean): ExitTransition =
        fadeOut(backFade) + scaleOut(goBack(byGesture), GrowOrigin.Center.scale)

    private fun <T> page(threshold: T) = spring(
        dampingRatio = 1f,
        stiffness = 480f,
        visibilityThreshold = threshold,
    )

    /** A page one level deeper slides in from the right, and the one below gives a little. */
    val pageEnter: EnterTransition = slideInHorizontally(page(IntOffset.VisibilityThreshold)) { it }
    fun pageExit(byGesture: Boolean): ExitTransition =
        slideOutHorizontally(goBack(byGesture)) { it }
    fun pageBelowEnter(byGesture: Boolean): EnterTransition =
        slideInHorizontally(goBack(byGesture)) { -it / 4 }
    val pageBelowExit: ExitTransition =
        slideOutHorizontally(page(IntOffset.VisibilityThreshold)) { -it / 4 }

    val sheetEnter: EnterTransition = slideInVertically(
        spring(
            dampingRatio = 0.86f,
            stiffness = 520f,
            visibilityThreshold = IntOffset.VisibilityThreshold,
        ),
    ) { it }
    val sheetExit: ExitTransition = slideOutVertically(
        spring(stiffness = 700f, visibilityThreshold = IntOffset.VisibilityThreshold),
    ) { it }
}
