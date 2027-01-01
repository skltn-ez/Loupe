package com.sira.loupe.ui.cleanup

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.sira.loupe.R
import com.sira.loupe.data.Choice
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineGrouper
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.photoEdge
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.viewer.rememberFullPicture
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.withSign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Where one card is. */
private class CardMotion {
    val x = Animatable(0f)
    val y = Animatable(0f)

    /** 0 while it waits below the front card, 1 once it is the front card. */
    val lift = Animatable(0f)
}

/** Where a card goes when it is sent: right to keep, left to delete, up to move to an album. */
enum class Direction { Left, Right, Up }

internal val Choice.direction: Direction
    get() = when (this) {
        Choice.Keep -> Direction.Right
        Choice.Trash -> Direction.Left
        is Choice.Move -> Direction.Up
    }

/** Moves the cards. What is decided about them is up to the caller. */
@Stable
class CardStackState(private val scope: CoroutineScope) {

    /** Decided already, but still on their way off the screen. The last one left last. */
    val leaving = mutableStateListOf<MediaItem>()

    internal var width = 0f
    internal var height = 0f
    private val motions = HashMap<Long, CardMotion>()

    private fun motion(key: Long) = motions.getOrPut(key) { CardMotion() }

    /** Sends the front card off. [next] is the one below it. */
    fun send(item: MediaItem, next: MediaItem?, to: Direction, velocity: Float = 0f) {
        val key = Favorites.keyFor(item)
        val card = motion(key)
        if (next != null) {
            // Goes on from the size it had while the front card was pulled aside.
            val pulled = SwipeMath.progress(card.x.value, width)
            now { motion(Favorites.keyFor(next)).lift.snapTo(pulled) }
        }
        leaving += item
        now {
            when (to) {
                Direction.Up -> card.y.animateTo(offScreenUp(), Motion.cardAway, velocity)
                Direction.Left, Direction.Right ->
                    card.x.animateTo(offScreen(to == Direction.Right), Motion.cardAway, velocity)
            }
            leaving -= item
            motions -= key
        }
    }

    /** Brings back a card that went off, or is still on its way. */
    fun bringBack(undone: Undone) {
        val card = motion(undone.key)
        val isUnderway = leaving.removeAll { Favorites.keyFor(it) == undone.key }
        val up = undone.went == Direction.Up
        now {
            // One still on its way turns around where it is. One that is gone starts from outside.
            if (!isUnderway) {
                card.x.snapTo(if (up) 0f else offScreen(undone.went == Direction.Right))
            }
            card.x.animateTo(0f, Motion.cardBack)
        }
        now {
            if (up && !isUnderway) card.y.snapTo(offScreenUp())
            card.y.animateTo(0f, Motion.cardBack)
        }
        now { card.lift.snapTo(1f) }
    }

    internal fun drag(key: Long, dx: Float, dy: Float) {
        val card = motion(key)
        now { card.x.snapTo(card.x.value + dx) }
        now { card.y.snapTo(card.y.value + dy) }
    }

    internal fun release(key: Long, velocity: Float = 0f) {
        val card = motion(key)
        now { card.x.animateTo(0f, Motion.cardBack, velocity) }
        now { card.y.animateTo(0f, Motion.cardBack) }
    }

    internal fun x(key: Long): Float = motion(key).x.value
    internal fun y(key: Long): Float = motion(key).y.value
    internal fun progress(key: Long): Float = SwipeMath.progress(x(key), width)
    internal fun lift(key: Long): Float = motion(key).lift.value

    internal suspend fun settle(key: Long, isFront: Boolean) {
        val lift = motion(key).lift
        if (isFront) lift.animateTo(1f, Motion.cardBack) else lift.snapTo(0f)
    }

    /** Far enough that no corner of the tilted card shows. */
    private fun offScreen(keep: Boolean) = width * if (keep) 1.5f else -1.5f

    /** Far enough above the top edge that no part of the card shows. */
    private fun offScreenUp() = -height * 1.5f

    private fun now(block: suspend CoroutineScope.() -> Unit) {
        scope.launch(start = CoroutineStart.UNDISPATCHED, block = block)
    }
}

@Composable
fun rememberCardStackState(): CardStackState {
    val scope = rememberCoroutineScope()
    return remember(scope) { CardStackState(scope) }
}

/** The first of [waiting] on top, to be swiped right to keep or left to delete. */
@Composable
fun CardStack(
    state: CardStackState,
    waiting: List<MediaItem>,
    isFavorite: (MediaItem) -> Boolean,
    onOpen: (MediaItem) -> Unit,
    /** Whether to keep the front card, and how fast it was let go. */
    onSwiped: (keep: Boolean, velocity: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val front = waiting.firstOrNull()
    val frontKey = front?.let(Favorites::keyFor)
    val currentOnSwiped by rememberUpdatedState(onSwiped)
    val below = waiting.take(CARDS)
    val away = state.leaving.filterNot { it in below }
    Box(
        modifier = modifier
            .onSizeChanged {
                state.width = it.width.toFloat()
                state.height = it.height.toFloat()
            }
            // On the ground below the cards, which stays still while they move.
            .pointerInput(frontKey) {
                if (frontKey == null) return@pointerInput
                val tracker = VelocityTracker()
                detectDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragCancel = { state.release(frontKey) },
                    onDragEnd = {
                        val velocity = tracker.calculateVelocity().x
                        val keep = SwipeMath.isKept(
                            state.x(frontKey), velocity, state.width, MIN_FLICK.toPx(),
                        )
                        if (keep == null) {
                            state.release(frontKey, velocity)
                        } else {
                            currentOnSwiped(keep, velocity)
                        }
                    },
                ) { change, by ->
                    tracker.addPointerInputChange(change)
                    change.consume()
                    state.drag(frontKey, by.x, by.y)
                }
            },
    ) {
        for (item in below.asReversed() + away.asReversed()) {
            val key = Favorites.keyFor(item)
            key(key) {
                val isFront = key == frontKey
                val isLeaving = item !in below
                if (!isLeaving) LaunchedEffect(isFront) { state.settle(key, isFront) }
                val isNext = !isLeaving && below.getOrNull(1) == item
                Card(
                    item = item,
                    isFavorite = isFavorite(item),
                    pull = { state.progress(key).withSign(state.x(key)) },
                    onOpen = if (isFront) ({ onOpen(item) }) else null,
                    modifier = Modifier.graphicsLayer {
                        val x = state.x(key)
                        translationX = x
                        translationY = state.y(key)
                        rotationZ = TILT * x / size.width
                        // The next card comes up as the front one is pulled aside.
                        val pulled = if (isNext && frontKey != null) state.progress(frontKey) else 0f
                        val scale = lerp(BELOW_SCALE, 1f, maxOf(state.lift(key), pulled))
                        scaleX = scale
                        scaleY = scale
                        shape = CardShape
                        clip = true
                    },
                )
            }
        }
    }
}

@Composable
private fun Card(
    item: MediaItem,
    isFavorite: Boolean,
    /** From -1 to 1, where letting go deletes or keeps it. */
    pull: () -> Float,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val skin = LocalSkin.current
    val day = remember(item) {
        val zone = ZoneId.systemDefault()
        val taken = Instant.ofEpochMilli(MediaGrouper.effectiveTimestamp(item))
        TimelineGrouper.dayLabel(taken.atZone(zone).toLocalDate(), LocalDate.now(zone))
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(skin.card)
            .photoEdge(CARD_CORNER)
            .then(
                if (onOpen == null) {
                    Modifier
                } else {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = null,
                        onClickLabel = "Open",
                        onClick = onOpen,
                    )
                },
            ),
    ) {
        AsyncImage(
            model = rememberFullPicture(item),
            contentDescription = if (item.isVideo) "Video" else "Photo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillLabel(day, height = LABEL_HEIGHT, contentPadding = LabelPadding, fill = LabelFill)
            if (item.isVideo) {
                PillLabel(
                    text = MediaGrouper.formatDuration(item.durationMs),
                    height = LABEL_HEIGHT,
                    contentPadding = LabelPadding,
                    icon = loupeIcon(R.drawable.ic_play),
                    fill = LabelFill,
                )
            }
            if (isFavorite) {
                Box(
                    modifier = Modifier
                        .size(LABEL_HEIGHT)
                        .background(LabelFill, PillShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = loupeIcon(R.drawable.ic_heart_fill),
                        contentDescription = "Favorite",
                        tint = DeleteRed,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        // Each in the corner that stays on the screen longest.
        Stamp(
            text = "Keep",
            icon = loupeIcon(R.drawable.ic_check),
            fill = skin.primary,
            ink = skin.onPrimary,
            shown = { pull() },
            modifier = Modifier.align(Alignment.TopStart),
        )
        Stamp(
            text = "Delete",
            icon = loupeIcon(R.drawable.ic_trash),
            fill = DeleteRed,
            ink = Color.White,
            shown = { -pull() },
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}

/** Says what letting go will do. [shown] is how visible it is. */
@Composable
private fun Stamp(
    text: String,
    icon: ImageVector,
    fill: Color,
    ink: Color,
    shown: () -> Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .padding(18.dp)
            .graphicsLayer { alpha = shown().coerceIn(0f, 1f) }
            .height(44.dp)
            .background(fill, PillShape)
            .padding(start = 14.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
        Text(text, color = ink, style = LoupeType.row)
    }
}

/** The front card and two below it, so that the next pictures are ready. */
private const val CARDS = 3
private const val BELOW_SCALE = 0.92f

/** Degrees at one width aside. */
private const val TILT = 12f

private val MIN_FLICK = 700.dp
private val CARD_CORNER = 28.dp
private val CardShape = RoundedCornerShape(CARD_CORNER)
private val LABEL_HEIGHT = 30.dp
private val LabelPadding = PaddingValues(horizontal = 11.dp)
private val LabelFill = Color.White.copy(alpha = 0.88f)
internal val DeleteRed = Color(0xFFD92D20)
