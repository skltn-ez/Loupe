package com.sira.loupe.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

/** Shared motion. Everything is a spring, so an interrupted move carries on smoothly. */
object Motion {
    const val THUMBNAIL_FADE_MS = 120

    val pressDown = spring<Float>(dampingRatio = 0.9f, stiffness = 1800f)
    val pressRelease = spring<Float>(dampingRatio = 0.5f, stiffness = 900f)
    val heartPop = spring<Float>(dampingRatio = 0.42f, stiffness = 900f)
    val switch = spring<Float>(dampingRatio = 0.7f, stiffness = 700f)
    val doubleTapZoom = spring<Float>(dampingRatio = 0.88f, stiffness = 460f)
    val navLens = spring<Float>(dampingRatio = 0.73f, stiffness = 420f)
    val navFold = spring<Float>(dampingRatio = 0.9f, stiffness = 600f)

    // Viewer controls.
    val fadeEnter: EnterTransition = fadeIn(spring(stiffness = 800f))
    val fadeExit: ExitTransition = fadeOut(spring(stiffness = 800f))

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

    /** A screen grows out of the thumbnail or cover that opened it, and shrinks back. */
    fun growEnter(from: GrowOrigin): EnterTransition =
        fadeIn(spring(stiffness = 900f)) +
            scaleIn(spring(dampingRatio = 0.88f, stiffness = 520f), from.scale, from.origin)

    fun growExit(to: GrowOrigin): ExitTransition =
        fadeOut(spring(stiffness = 620f)) +
            scaleOut(spring(dampingRatio = 0.95f, stiffness = 620f), to.scale, to.origin)
}
