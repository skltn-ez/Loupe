package com.sira.loupe.ui.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sira.loupe.R
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.GlassScreen
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.viewer.frame.Box4
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A photo just saved, [width] by [height] pixels, and where it was on the page. [picture] shows
 * it, perhaps smaller.
 */
@Stable
class SavedPhoto(val picture: ImageBitmap, width: Int, height: Int, internal val from: Box4) {
    val size: String = Labels.pixels(width, height)
}

/** Flash, then the picture shrinks to the corner with a way to look at it. */
@Composable
fun SavedPhotoNote(
    photo: SavedPhoto?,
    onView: () -> Unit,
    onGone: () -> Unit,
) {
    if (photo == null) return
    val currentOnGone by rememberUpdatedState(onGone)
    val shrink = remember(photo) { Animatable(0f) }
    val flash = remember(photo) { Animatable(0.8f) }
    val shown = remember(photo) { Animatable(0f) }
    LaunchedEffect(photo) {
        launch { flash.animateTo(0f, spring(stiffness = 260f)) }
        launch { shrink.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 300f)) }
        launch { shown.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 600f)) }
        delay(SHOWN_MS)
        shown.animateTo(0f, spring(stiffness = 600f))
        currentOnGone()
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val page = constraints
        val noteBottom = if (maxHeight < STRIP_MIN_HEIGHT) NoteBottom else NoteBottom + 54.dp
        val density = LocalDensity.current
        val bottom = WindowInsets.navigationBars.getBottom(density)
        val to = remember(photo, page, bottom, noteBottom, density) {
            with(density) {
                val scale = min(72.dp.toPx() / photo.from.width, 104.dp.toPx() / photo.from.height)
                val width = photo.from.width * scale
                val height = photo.from.height * scale
                Box4(
                    left = 16.dp.toPx() + (72.dp.toPx() - width) / 2,
                    top = page.maxHeight - bottom - noteBottom.toPx() - height,
                    width = width,
                    height = height,
                )
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val p = shrink.value
            val left = lerp(photo.from.left, to.left, p)
            val top = lerp(photo.from.top, to.top, p)
            val width = lerp(photo.from.width, to.width, p)
            val height = lerp(photo.from.height, to.height, p)
            val corner = CornerRadius(12.dp.toPx() * p.coerceIn(0f, 1f))
            // Leaves with the note, but is there in full from the start.
            val alpha = if (shrink.isRunning) 1f else shown.value.coerceIn(0f, 1f)
            val outline = Path().apply {
                addRoundRect(RoundRect(Rect(Offset(left, top), Size(width, height)), corner))
            }
            clipPath(outline) {
                drawImage(
                    image = photo.picture,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(width.roundToInt(), height.roundToInt()),
                    alpha = alpha,
                    filterQuality = FilterQuality.Medium,
                )
            }
            drawPath(outline, Color.White, alpha = alpha, style = Stroke(2.5.dp.toPx()))
            drawRect(Color.White, alpha = flash.value.coerceIn(0f, 1f))
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 100.dp, end = 16.dp, bottom = noteBottom)
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = shown.value.coerceIn(0f, 1f)
                    translationY = 12.dp.toPx() * (1f - shown.value)
                }
                .background(LocalSkin.current.card, RoundedCornerShape(28.dp))
                .padding(start = 18.dp, top = 6.dp, end = 6.dp, bottom = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Photo saved", style = LoupeType.button, color = LocalSkin.current.text)
                Text(photo.size, style = LoupeType.rowNote, color = LocalSkin.current.quiet)
            }
            PillButton(
                text = "View",
                onClick = onView,
                fill = LocalSkin.current.primary,
                ink = LocalSkin.current.onPrimary,
                style = LoupeType.group,
                contentPadding = PaddingValues(horizontal = 20.dp),
            )
        }
    }
}

private const val SHOWN_MS = 4_200L

/** Above the action pill and the scrubber; the strip between them takes 54dp more. */
private val NoteBottom = 142.dp

/** The saved photo by itself, over the video it came from. */
@Composable
fun SavedPhotoPage(photo: SavedPhoto?, onClose: () -> Unit) {
    BackHandler(enabled = photo != null, onBack = onClose)
    AnimatedContent(
        targetState = photo,
        transitionSpec = {
            (Motion.fadeEnter + scaleIn(Motion.sheet, initialScale = 0.92f)) togetherWith
                Motion.fadeExit
        },
        label = "savedPhoto",
    ) { shown ->
        if (shown != null) {
            GlassScreen(
                background = Color.Black,
                plate = viewerPlate(),
                overlay = {
                    Row(
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PillIconButton(
                            icon = loupeIcon(R.drawable.ic_back),
                            contentDescription = "Back",
                            onClick = onClose,
                        )
                        PillLabel("Saved photo, ${shown.size}")
                    }
                },
            ) {
                Image(
                    bitmap = shown.picture,
                    contentDescription = "Saved photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        // Nothing under it should react to taps.
                        .pointerInput(Unit) { detectTapGestures {} },
                )
            }
        }
    }
}
