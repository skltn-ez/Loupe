package com.sira.loupe.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class LoupeTab(val route: String, val label: String)

val LoupeTabs = listOf(
    LoupeTab(route = "pictures", label = "Pictures"),
    LoupeTab(route = "albums", label = "Albums"),
    LoupeTab(route = "videos", label = "Videos"),
)

private val PressEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f) // CSS ease-out

/**
 * The three tabs on clear glass, in the middle. The bar shrinks to [NavBarMath.SCROLL_SCALE]
 * around its middle while the tab under it scrolls, and springs back after it stops. A
 * back-to-top pill floats above it while [showTopButton].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingNavBar(
    selectedRoute: String?,
    onTabSelected: (String) -> Unit,
    onBackToTop: () -> Unit,
    modifier: Modifier = Modifier,
    showTopButton: Boolean = false,
    isScrolling: Boolean = false,
) {
    val selectedIndex = LoupeTabs.indexOfFirst { it.route == selectedRoute }
        .coerceAtLeast(0)
    val top by animateFloatAsState(
        targetValue = if (showTopButton) 1f else 0f,
        animationSpec = if (showTopButton) Motion.topButton else Motion.topButtonExit,
        label = "topButton",
    )
    var isSmall by remember { mutableStateOf(false) }
    LaunchedEffect(isScrolling) {
        if (!isScrolling) delay(NavBarMath.GROW_BACK_DELAY_MS)
        isSmall = isScrolling
    }
    // Read only while drawing, so the bar isn't composed again for every frame of a scroll.
    val barScale = animateFloatAsState(
        targetValue = if (isSmall) NavBarMath.SCROLL_SCALE else 1f,
        animationSpec = Motion.navShrink,
        label = "barScale",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val slot = NavBarMath.slotForScreenWidth(maxWidth.value)
        val barWidth = NavBarMath.barWidthDp(slot)
        val barHeight = NavBarMath.HEIGHT_DP
        val slotDp = slot.dp

        // Shared lens: fractional tab position, springs between tabs.
        val lens = remember { Animatable(selectedIndex.toFloat()) }
        LaunchedEffect(selectedIndex) {
            lens.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = Motion.navLens,
            )
        }
        val press = remember { Animatable(0f) }
        val density = LocalDensity.current.density
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val currentSlot by rememberUpdatedState(slot)
        val currentOnTabSelected by rememberUpdatedState(onTabSelected)
        var isDragging by remember { mutableStateOf(false) }
        var dragVelocity by remember { mutableFloatStateOf(0f) }
        var dragLens by remember { mutableFloatStateOf(0f) }
        val effectiveVelocity =
            if (isDragging) kotlin.math.abs(dragVelocity) else kotlin.math.abs(lens.velocity)
        val effectiveStretch = NavBarMath.stretchForVelocity(effectiveVelocity)

        if (top > 0.02f) {
            PillIconButton(
                icon = loupeIcon(R.drawable.ic_up),
                contentDescription = "Back to top",
                onClick = onBackToTop,
                modifier = Modifier
                    .padding(bottom = (barHeight + NavBarMath.TOP_BUTTON_GAP_DP).dp)
                    .graphicsLayer {
                        alpha = top.coerceIn(0f, 1f)
                        // Pops up out of the bar, a little too far and back.
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        translationY = (1f - top) * 28.dp.toPx() +
                            NavBarMath.topEdgeDropDp(barScale.value).dp.toPx()
                        scaleX = 0.2f + 0.8f * top
                        scaleY = 0.2f + 0.8f * top
                    },
                size = NavBarMath.TOP_BUTTON_HEIGHT_DP.dp,
                width = NavBarMath.TOP_BUTTON_WIDTH_DP.dp,
                iconSize = 16.dp,
            )
        }
        Box(
            modifier = Modifier
                .width(barWidth.dp)
                .height(barHeight.dp)
                .graphicsLayer {
                    scaleX = barScale.value
                    scaleY = barScale.value
                }
                .frosted(PillShape)
                .pointerInput(Unit) {
                    // Tap = select now; long-press 220ms + drag = slide-to-select
                    // (lens follows finger 1:1, commits on release).
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var slideActive = false
                        var released = false
                        var lastLens = NavBarMath.fingerToLens(
                            down.position.x / density,
                            currentSlot,
                        )
                        var lastT = down.uptimeMillis

                        val longPressJob = scope.launch {
                            delay(220)
                            if (!released) {
                                slideActive = true
                                isDragging = true
                                dragLens = lastLens
                                scope.launch {
                                    press.animateTo(
                                        1f,
                                        tween(220, easing = PressEaseOut),
                                    )
                                }
                            }
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: break
                            if (change.pressed) {
                                val xDp = change.position.x / density
                                val l = NavBarMath.fingerToLens(xDp, currentSlot)
                                if (slideActive) {
                                    val now = change.uptimeMillis
                                    val dt = (now - lastT).coerceAtLeast(1)
                                    dragVelocity = (l - lastLens) / (dt / 1000f)
                                    dragLens = l
                                }
                                lastLens = l
                                lastT = change.uptimeMillis
                            } else {
                                released = true
                                break
                            }
                        }
                        longPressJob.cancel()

                        val upX = lastLens // lens already tracks finger when sliding
                        if (slideActive) {
                            val target = NavBarMath.lensTarget(upX)
                            scope.launch {
                                lens.snapTo(dragLens)
                                lens.animateTo(
                                    target.toFloat(),
                                    Motion.navLens,
                                    initialVelocity = dragVelocity,
                                )
                            }
                            scope.launch {
                                press.animateTo(0f, tween(220, easing = PressEaseOut))
                            }
                            isDragging = false
                            dragVelocity = 0f
                            // select on release
                            currentOnTabSelected(LoupeTabs[target].route)
                        } else {
                            // plain tap: select the tab under the finger
                            val target = NavBarMath.lensTarget(upX)
                            currentOnTabSelected(LoupeTabs[target].route)
                        }
                    }
                }
                .padding(NavBarMath.PAD_DP.dp),
        ) {
            val lensPos = if (isDragging) dragLens else lens.value
            val pressValue = press.value

            // Lens pill behind the cells.
            val lensWidth = NavBarMath.lensWidthDp(slot, effectiveStretch, pressValue)
            val lensHeight = NavBarMath.lensHeightDp(barHeight, pressValue)
            val lensCenterX = NavBarMath.lensCenterXDp(0f, slot, lensPos)
            LensPill(
                width = lensWidth.dp,
                height = lensHeight.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (lensCenterX - lensWidth / 2f).dp),
            )

            Row(Modifier.fillMaxSize()) {
                LoupeTabs.forEachIndexed { index, tab ->
                    NavCell(
                        tab = tab,
                        slotWidth = slotDp,
                        near = NavBarMath.nearFor(lensPos, index),
                        press = pressValue,
                        selected = index == selectedIndex,
                        onClick = { currentOnTabSelected(tab.route) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LensPill(width: Dp, height: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width, height)
            .selectedOnGlass(LocalSkin.current.glassSelected),
    )
}

@Composable
private fun NavCell(
    tab: LoupeTab,
    slotWidth: Dp,
    near: Float,
    press: Float,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scale = 1f + 0.12f * near * press
    Box(
        modifier = Modifier
            .width(slotWidth)
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            // The bar itself handles touches; this is for TalkBack.
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.Tab
                onClick {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = tab.label, style = LoupeType.button, color = LocalSkin.current.glassInk, maxLines = 1)
    }
}
