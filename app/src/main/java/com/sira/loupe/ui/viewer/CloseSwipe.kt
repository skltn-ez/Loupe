package com.sira.loupe.ui.viewer

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import com.sira.loupe.ui.viewer.frame.Box4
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

    private fun scale(page: Size) = 1f - 0.5f * (abs(dragY.value) / page.height).coerceIn(0f, 1f)

    /** Moves and shrinks [layer] with the finger. */
    fun move(layer: GraphicsLayerScope) = with(layer) {
        translationY = dragY.value
        scaleX = scale(size)
        scaleY = scaleX
    }

    /** Where [box] of a [page] is after [move]. */
    fun moved(box: Box4, page: Size): Box4 {
        val scale = scale(page)
        return Box4(
            left = page.width / 2 + (box.left - page.width / 2) * scale,
            top = page.height / 2 + (box.top - page.height / 2) * scale + dragY.value,
            width = box.width * scale,
            height = box.height * scale,
        )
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
internal fun Modifier.followsSwipe(swipe: CloseSwipe): Modifier = graphicsLayer { swipe.move(this) }
