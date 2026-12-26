package com.sira.loupe.ui.grid

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.frosted
import com.sira.loupe.ui.components.headerClearance
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.pillInk
import com.sira.loupe.ui.theme.Motion
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private val HandleHeight = 48.dp
private const val HIDE_AFTER_MS = 1500L

/** Below this many screens of photos, plain scrolling is quick enough. */
private const val MIN_SCREENS = 3

/**
 * Handle on the right edge that shows while the grid scrolls. Dragging it moves through
 * the whole grid, naming the month and marking the years. [dates] has one day per list
 * position.
 */
@Composable
fun BoxScope.DateHandle(gridState: LazyListState, dates: List<LocalDate>, bottomSpace: Dp) {
    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    // Fixed during a drag: the number of items on screen varies with the day headers.
    var dragLastFirst by remember { mutableIntStateOf(0) }
    var visible by remember { mutableStateOf(false) }

    val lastFirst by remember(gridState) {
        derivedStateOf {
            gridState.layoutInfo.run { totalItemsCount - visibleItemsInfo.size }
        }
    }
    val longEnough by remember(gridState) {
        derivedStateOf {
            gridState.layoutInfo.run {
                visibleItemsInfo.isNotEmpty() &&
                    totalItemsCount >= visibleItemsInfo.size * MIN_SCREENS
            }
        }
    }

    LaunchedEffect(gridState, dragging) {
        snapshotFlow { gridState.isScrollInProgress || dragging }.collectLatest { moving ->
            if (moving) {
                visible = true
            } else {
                delay(HIDE_AFTER_MS)
                visible = false
            }
        }
    }
    // Only the latest position matters; a slow frame skips the ones in between.
    LaunchedEffect(gridState, dragging) {
        if (!dragging) return@LaunchedEffect
        snapshotFlow { DateScroll.index(dragPosition, dragLastFirst) }
            .collectLatest { gridState.scrollToItem(it) }
    }

    AnimatedVisibility(
        visible = visible && longEnough,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = headerClearance(), bottom = bottomSpace),
        enter = Motion.fadeEnter,
        exit = Motion.fadeExit,
    ) {
        val bounds = remember { HandleBounds() }
        BoxWithConstraints(
            Modifier
                .fillMaxHeight()
                .onPlaced { bounds.track = it },
        ) {
            val travel = with(LocalDensity.current) { (maxHeight - HandleHeight).toPx() }
            fun gridPosition() = when {
                !gridState.canScrollForward -> 1f
                else -> DateScroll.position(gridState.firstVisibleItemIndex, lastFirst)
            }
            // Read while placing, so scrolling only moves the handle.
            fun handleY() =
                ((if (dragging) dragPosition else gridPosition()) * travel).roundToInt()

            if (dragging) {
                val marks = remember(dates, dragLastFirst, maxHeight) {
                    DateScroll.yearMarks(dates, dragLastFirst, minGap = 30.dp / maxHeight)
                }
                marks.forEach { mark ->
                    PillLabel(
                        text = mark.year.toString(),
                        height = 22.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = (HandleHeight - 22.dp) / 2, end = 52.dp)
                            .offset { IntOffset(0, (mark.position * travel).roundToInt()) },
                    )
                }
                val date = dates.getOrNull(DateScroll.index(dragPosition, dragLastFirst))
                if (date != null) {
                    PillLabel(
                        text = DateScroll.label(date),
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = (HandleHeight - 40.dp) / 2, end = 112.dp)
                            .offset { IntOffset(0, handleY()) },
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, handleY()) }
                    .size(48.dp, HandleHeight)
                    .systemGestureExclusion()
                    .onPlaced { bounds.handle = it }
                    .pointerInput(gridState, travel) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            dragLastFirst = lastFirst
                            dragPosition = gridPosition()
                            // The handle moves under the finger, so measure on the still track.
                            val grabbedAt = bounds.trackY(down.position) - dragPosition * travel
                            dragging = true
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val finger = event.changes.firstOrNull { it.id == down.id }
                                    if (finger != null && travel > 0f) {
                                        val top = bounds.trackY(finger.position) - grabbedAt
                                        dragPosition = (top / travel).coerceIn(0f, 1f)
                                        finger.consume()
                                    }
                                } while (finger?.pressed == true)
                            } finally {
                                dragging = false
                            }
                        }
                    }
                    // TalkBack scrolls the grid itself.
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .width(28.dp)
                        .fillMaxHeight()
                        .frosted(PillShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = loupeIcon(R.drawable.ic_scroll),
                        contentDescription = null,
                        tint = pillInk(),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private class HandleBounds {
    var track: LayoutCoordinates? = null
    var handle: LayoutCoordinates? = null

    /** Height in the track of a point given in the handle's own coordinates. */
    fun trackY(inHandle: Offset): Float {
        val from = handle?.takeIf { it.isAttached } ?: return inHandle.y
        val to = track?.takeIf { it.isAttached } ?: return inHandle.y
        return to.localPositionOf(from, inHandle).y
    }
}
