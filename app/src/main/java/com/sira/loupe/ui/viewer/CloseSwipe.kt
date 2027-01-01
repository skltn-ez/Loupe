package com.sira.loupe.ui.viewer

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A swipe down that moves a page with the finger and closes the viewer when it is let go far enough. */
@Stable
internal class CloseSwipe(
    private val scope: CoroutineScope,
    private val onClose: () -> Unit,
) {
    val dragY = Animatable(0f)

    // One swipe closes only one screen, also when a second follows while this one fades.
    private var isClosing = false

    fun drag(y: Float) {
        scope.launch { dragY.snapTo(y) }
    }

    /** The finger lifted; if not [isDone], the page goes back to its place. */
    fun end(isDone: Boolean) {
        if (!isDone) {
            scope.launch { dragY.animateTo(0f) }
        } else if (!isClosing) {
            isClosing = true
            onClose()
        }
    }
}

@Composable
internal fun rememberCloseSwipe(onClose: () -> Unit): CloseSwipe {
    val scope = rememberCoroutineScope()
    val currentOnClose by rememberUpdatedState(onClose)
    return remember(scope) { CloseSwipe(scope) { currentOnClose() } }
}

/** Moves and shrinks the page with the finger while it is dragged down. */
internal fun Modifier.followsSwipe(swipe: CloseSwipe): Modifier = graphicsLayer {
    val scale = 1f - 0.5f * (abs(swipe.dragY.value) / size.height).coerceIn(0f, 1f)
    translationY = swipe.dragY.value
    scaleX = scale
    scaleY = scale
}
