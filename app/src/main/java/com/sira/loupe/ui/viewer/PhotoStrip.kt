package com.sira.loupe.ui.viewer

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.Thumbnail
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.theme.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Follows the pager, or leads it while the strip itself is dragged or tapped. That counts as
 * one long scroll of the pager, so nothing plays until the strip is still again.
 */
@Stable
class PhotoStripState(private val pager: PagerState, private val scope: CoroutineScope) {
    /** Set only while the strip leads. */
    private var own by mutableStateOf<Float?>(null)
    private var job: Job? = null
    private var session: Any? = null
    private var held = false
    private var target = 0
    private var velocity = 0f
    private var shownAt = 0L

    val position: Float
        get() = own ?: (pager.currentPage + pager.currentPageOffsetFraction)

    val isMoving: Boolean get() = own != null

    /** Where the strip is taking the pager, past all pages in between. */
    private var heading by mutableStateOf<Int?>(null)

    /** The page that was picked, or else the one mostly on screen. */
    val page: Int get() = heading ?: pager.currentPage

    fun grab() {
        held = true
        heading = null
        lead()
    }

    fun drag(by: Float) {
        // A finger on the photo itself may have taken over.
        if (own != null) own = StripMath.drag(position, by, pager.pageCount)
    }

    fun release(speed: Float) {
        velocity = speed
        target = StripMath.flickTarget(position, speed, pager.pageCount)
        held = false
        if (own != null) heading = target
    }

    fun goTo(page: Int) {
        velocity = 0f
        target = page
        held = false
        lead()
        heading = target
    }

    private fun lead() {
        if (own != null && job?.isActive == true) return
        own = position
        val mine = Any()
        session = mine
        job = scope.launch {
            try {
                pager.scroll(MutatePriority.UserInput) {
                    fun show(page: Int) {
                        if (page != pager.currentPage) with(pager) { updateCurrentPage(page) }
                    }
                    while (true) {
                        while (held) {
                            withFrameNanos { now -> showInTime(now, ::show) }
                        }
                        val end = target
                        AnimationState(position, velocity).animateTo(end.toFloat(), Motion.strip) {
                            if (held || target != end) {
                                cancelAnimation()
                            } else {
                                own = StripMath.drag(value, 0f, pager.pageCount)
                                showInTime(lastFrameTimeNanos, ::show)
                            }
                        }
                        if (!held && target == end) {
                            show(end)
                            break
                        }
                    }
                }
            } finally {
                if (session === mine) {
                    own = null
                    heading = null
                }
            }
        }
    }

    /** A fast flick passes more pictures than the phone can open, so it shows only some. */
    private fun showInTime(now: Long, show: (Int) -> Unit) {
        if (now - shownAt < SHOW_EVERY_NANOS) return
        val page = StripMath.nearest(position, pager.pageCount)
        if (page == pager.currentPage) return
        shownAt = now
        show(page)
    }

    private companion object {
        const val SHOW_EVERY_NANOS = 70_000_000L
    }
}

@Composable
fun rememberPhotoStripState(pager: PagerState): PhotoStripState {
    val scope = rememberCoroutineScope()
    return remember(pager, scope) { PhotoStripState(pager, scope) }
}

/** Small pictures of what is before and after the one on screen. Drag or tap to go there. */
@Composable
fun PhotoStrip(
    items: List<MediaItem>,
    state: PhotoStripState,
    onTouch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnTouch by rememberUpdatedState(onTouch)
    BoxWithConstraints(modifier.fillMaxWidth().height(StripHeight)) {
        val pitch = with(LocalDensity.current) { (TileWidth + TileGap).toPx() }
        val halfCount = constraints.maxWidth / 2f / pitch
        val window by remember(state, halfCount, items.size) {
            derivedStateOf { StripMath.window(state.position, halfCount, items.size) }
        }
        val current by remember(state, items.size) {
            derivedStateOf { StripMath.nearest(state.position, items.size) }
        }
        val drag = rememberDraggableState { state.drag(-it / pitch) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(StripHeight)
                .draggable(
                    state = drag,
                    orientation = Orientation.Horizontal,
                    startDragImmediately = state.isMoving,
                    onDragStarted = {
                        currentOnTouch()
                        state.grab()
                    },
                    onDragStopped = { speed ->
                        currentOnTouch()
                        state.release(-speed / pitch)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            for (index in window) {
                val item = items[index]
                key(Favorites.keyFor(item)) {
                    StripTile(
                        item = item,
                        label = Labels.counter(index + 1, items.size),
                        selected = { current == index },
                        onClick = {
                            currentOnTouch()
                            state.goTo(index)
                        },
                        modifier = Modifier.graphicsLayer {
                            val distance = index - state.position
                            val scale = 1f + GROWTH * StripMath.growth(distance)
                            // The ones beside the bigger picture make room for it.
                            val room = TileWidth.toPx() * GROWTH / 2 * distance.coerceIn(-1f, 1f)
                            translationX = distance * pitch + room
                            scaleX = scale
                            scaleY = scale
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StripTile(
    item: MediaItem,
    label: String,
    selected: () -> Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(TileWidth, TileHeight)
            .clip(TileCorners)
            .background(TileEmpty)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "${if (item.isVideo) "Video" else "Photo"} $label"
                this.selected = selected()
            },
    ) {
        Thumbnail(uri = item.contentUri, contentDescription = null, side = THUMBNAIL_SIDE)
        if (item.isVideo) {
            Icon(
                imageVector = loupeIcon(R.drawable.ic_play),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(9.dp),
            )
        }
    }
}

private val TileWidth = 27.dp
private val TileHeight = 36.dp
private val TileGap = 4.dp
private val StripHeight = 44.dp
private val TileCorners = RoundedCornerShape(3.dp)
private val TileEmpty = Color(0xFF1C1C1E)

/** How much bigger the picture on screen is than the others. */
private const val GROWTH = 0.2f

/** In pixels: enough to stand in for the photo itself while that loads. */
private const val THUMBNAIL_SIDE = 256
