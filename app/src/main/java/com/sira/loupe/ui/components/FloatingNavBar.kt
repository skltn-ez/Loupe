package com.sira.loupe.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sira.loupe.R
import com.sira.loupe.ui.theme.Accent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class LoupeTab(
    val route: String,
    val label: String,
    @DrawableRes val icon: Int,
)

val LoupeTabs = listOf(
    LoupeTab(route = "pictures", label = "Pictures", icon = R.drawable.ic_nav_image),
    LoupeTab(route = "albums", label = "Albums", icon = R.drawable.ic_nav_albums),
    LoupeTab(route = "videos", label = "Videos", icon = R.drawable.ic_nav_videos),
)

// Classic nav chrome: #1C1C1C @ 0.85, 1dp white@0.09 border, dual soft shadows.
private val NavBarBackground = Color(0xD91C1C1C)
private val NavBarBorder = Color.White.copy(alpha = 0.09f)
private val ShadowOuter = Color(0x73000000) // black @ 0.45
private val ShadowInner = Color(0x4D000000) // black @ 0.30
private val PillShape = RoundedCornerShape(percent = 50)
private val InactiveTint = Color(0xFF9CA3AF)
private val LensRest = Color(0x337AA7FF) // accent @ 0.20
private val LensPressed = Color.White.copy(alpha = 0.12f)
private val PressEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f) // CSS ease-out
private val LensSpringSpec = spring<Float>(dampingRatio = 0.8f, stiffness = 700f)
private val CompactEase = CubicBezierEasing(0.42f, 0f, 0.58f, 1f) // ease-in-out-cubic

@Composable
fun FloatingNavBar(
    selectedRoute: String?,
    onTabSelected: (String) -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = LoupeTabs.indexOfFirst { it.route == selectedRoute }
        .coerceAtLeast(0)
    val fold by animateFloatAsState(
        targetValue = if (compact) 1f else 0f,
        animationSpec = tween(200, easing = CompactEase),
        label = "navFold",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val slot = NavBarMath.slotForScreenWidth(maxWidth.value) *
            NavBarMath.compactSlotScale(fold)
        val barWidth = NavBarMath.barWidthDp(slot)
        val barHeight = NavBarMath.barHeightDp(fold)
        val slotDp = slot.dp
        val barHeightDp = barHeight.dp
        val iconSize = NavBarMath.iconSizeDp(fold).dp
        val labelAlpha = NavBarMath.labelOpacity(fold)

        // Shared lens: fractional tab position, springs between tabs.
        val lens = remember { Animatable(selectedIndex.toFloat()) }
        LaunchedEffect(selectedIndex) {
            lens.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = LensSpringSpec,
            )
        }
        val stretch = NavBarMath.stretchForVelocity(kotlin.math.abs(lens.velocity))
        val press = remember { Animatable(0f) } // Task 4 drives this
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

        Box(
            modifier = Modifier
                .width(barWidth.dp)
                .height(barHeightDp)
                .shadow(
                    elevation = 18.dp,
                    shape = PillShape,
                    ambientColor = ShadowOuter,
                    spotColor = ShadowOuter,
                )
                .shadow(
                    elevation = 3.dp,
                    shape = PillShape,
                    ambientColor = ShadowInner,
                    spotColor = ShadowInner,
                )
                .clip(PillShape)
                .background(NavBarBackground)
                .border(1.dp, NavBarBorder, PillShape)
                .pointerInput(Unit) {
                    // Not keyed on slot: it changes every frame of the fold, and a
                    // restart there would swallow taps.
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
                                    LensSpringSpec,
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
                press = pressValue,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (lensCenterX - lensWidth / 2f).dp),
            )

            Row(Modifier.fillMaxSize()) {
                LoupeTabs.forEachIndexed { index, tab ->
                    NavCell(
                        tab = tab,
                        slotWidth = slotDp,
                        iconSize = iconSize,
                        labelAlpha = labelAlpha,
                        near = NavBarMath.nearFor(lensPos, index),
                        press = pressValue,
                        selected = index == selectedIndex,
                    )
                }
            }
        }
    }
}

@Composable
private fun LensPill(
    width: Dp,
    height: Dp,
    press: Float,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(height / 2)
    val fill = lerpColor(LensRest, LensPressed, press)
    val borderAlpha = 0.06f + 0.25f * press
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(fill)
            .border(1.dp, Color.White.copy(alpha = borderAlpha), shape),
    )
}

@Composable
private fun NavCell(
    tab: LoupeTab,
    slotWidth: Dp,
    iconSize: Dp,
    labelAlpha: Float,
    near: Float,
    press: Float,
    selected: Boolean,
) {
    val tint = lerpColor(InactiveTint, Accent, near)
    val weight = if (near > 0.5f) FontWeight.Bold else FontWeight.SemiBold
    val scale = 1f + 0.12f * near * press
    Column(
        modifier = Modifier
            .width(slotWidth)
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
        BasicText(
            text = tab.label,
            style = TextStyle(
                color = tint,
                fontSize = 10.5.sp,
                fontWeight = weight,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(),
            modifier = Modifier
                .alpha(labelAlpha)
                .padding(top = 2.dp),
        )
    }
}

private fun lerpColor(from: Color, to: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * f,
        green = from.green + (to.green - from.green) * f,
        blue = from.blue + (to.blue - from.blue) * f,
        alpha = from.alpha + (to.alpha - from.alpha) * f,
    )
}
