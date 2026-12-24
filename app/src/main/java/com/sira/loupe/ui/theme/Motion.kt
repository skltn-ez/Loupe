package com.sira.loupe.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

/** Shared motion: things arrive in ~200 ms and leave a little faster. */
object Motion {
    const val ENTER_MS = 200
    const val EXIT_MS = 140
    const val THUMBNAIL_FADE_MS = 120

    val press = spring<Float>(dampingRatio = 0.7f, stiffness = 900f)

    val fadeEnter: EnterTransition = fadeIn(tween(ENTER_MS, easing = LinearOutSlowInEasing))
    val fadeExit: ExitTransition = fadeOut(tween(EXIT_MS, easing = FastOutLinearInEasing))

    // Viewer grows out of the grid and shrinks back into it.
    val viewerEnter: EnterTransition =
        fadeEnter + scaleIn(tween(ENTER_MS, easing = LinearOutSlowInEasing), initialScale = 0.94f)
    val viewerPopExit: ExitTransition =
        fadeExit + scaleOut(tween(EXIT_MS, easing = FastOutLinearInEasing), targetScale = 0.94f)

    // Album page slides a short way in from the right.
    val albumEnter: EnterTransition =
        fadeEnter + slideInHorizontally(tween(ENTER_MS, easing = LinearOutSlowInEasing)) { it / 10 }
    val albumPopExit: ExitTransition =
        fadeExit + slideOutHorizontally(tween(EXIT_MS, easing = FastOutLinearInEasing)) { it / 10 }
}
