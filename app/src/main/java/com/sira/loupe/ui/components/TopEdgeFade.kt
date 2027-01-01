package com.sira.loupe.ui.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.theme.LocalSkin

/** Scroll distance over which the top edge goes from sharp to fully faded. */
private val FadeDistance = 56.dp

object TopEdgeMath {
    /** 0 at the top of the list, 1 once [scrolled] reaches [distance], eased at both ends. */
    fun fade(scrolled: Float, distance: Float): Float {
        val t = (scrolled / distance).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/**
 * Dissolves scrolling content into the plain background as it reaches the status bar.
 * [scrolled] is read while drawing, so scrolling never recomposes for it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Modifier.topEdgeFade(scrolled: () -> Float): Modifier {
    val background = LocalSkin.current.background
    val statusBar = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    return drawWithCache {
        val end = (statusBar + 32.dp).toPx()
        val veil = Brush.verticalGradient(
            (statusBar / 2).toPx() / end to background.copy(alpha = 0.94f),
            (statusBar + 8.dp).toPx() / end to background.copy(alpha = 0.6f),
            1f to background.copy(alpha = 0f),
            endY = end,
        )
        onDrawWithContent {
            drawContent()
            val fade = TopEdgeMath.fade(scrolled(), FadeDistance.toPx())
            if (fade > 0f) drawRect(veil, size = Size(size.width, end), alpha = fade)
        }
    }
}
