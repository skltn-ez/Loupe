package com.sira.loupe.ui.cleanup

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sira.loupe.R
import com.sira.loupe.data.AlbumMove
import com.sira.loupe.data.AlbumName
import com.sira.loupe.data.Choice
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.FolderPlace
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.ViewerActions
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.AlbumTitle
import com.sira.loupe.ui.components.BackButton
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.GlassScreen
import com.sira.loupe.ui.components.MediaCell
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.PrimaryButton
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.grid.MosaicLayout
import com.sira.loupe.ui.rememberTrashRequest
import com.sira.loupe.ui.rememberWriteRequest
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion

/** Whether what is about to go to the trash is on screen, and what opened it. */
private enum class Review { Closed, Opened, OnTheWayOut }

/**
 * Goes through a grid's items one by one: right to keep, left to delete, up to move to an album.
 * Nothing is trashed or moved before the list of those to change has been seen and Android has asked.
 */
@Composable
fun CleanUpScreen(
    viewModel: CleanUpViewModel,
    onOpenItem: (MediaItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val favorites by viewModel.favoriteKeys.collectAsState()
    val context = LocalContext.current
    val piles = state.piles
    val waiting = piles.waiting
    val toTrash = piles.toTrash
    val toMove = piles.toMove
    val moving = toMove.values.sumOf { it.size }
    // Deletions and moves together: what the review list and its pill are about.
    val pending = toTrash.size + moving
    val hasPending = pending > 0
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    val cards = rememberCardStackState()
    var review by rememberSaveable { mutableStateOf(Review.Closed) }
    LaunchedEffect(state.isLoading, hasPending) {
        if (!state.isLoading && !hasPending) review = Review.Closed
    }
    // After the last card there is only the list left.
    val isDone = waiting.isEmpty() && cards.leaving.isEmpty()
    val isReviewing = hasPending && (review != Review.Closed || isDone)

    // Once nothing is left to move or delete, the list closes, or leaves if it was opened on the way out.
    fun closeIfDone() {
        val left = viewModel.state.value.piles
        if (left.toMove.isNotEmpty() || left.toTrash.isNotEmpty()) return
        val isLeaving = review == Review.OnTheWayOut
        review = Review.Closed
        if (isLeaving) onBack()
    }
    val requestTrash = rememberTrashRequest(trash = true) { trashed ->
        viewModel.onTrashed(trashed)
        closeIfDone()
    }
    val requestMove = rememberWriteRequest { moved ->
        viewModel.moveNow(moved) { failed ->
            if (failed > 0) {
                Toast.makeText(context, "${Labels.count(failed)} couldn't be moved", Toast.LENGTH_LONG).show()
            }
            closeIfDone()
        }
    }

    val toCards = isReviewing && review == Review.Opened && waiting.isNotEmpty()
    val toReview = !isReviewing && hasPending
    // Lambdas below, not ::back or ::decide: those count as equal even after what they use has
    // changed, so Compose would hold on to the first one.
    fun back() = when {
        toCards -> review = Review.Closed
        toReview -> review = Review.OnTheWayOut
        else -> onBack()
    }
    BackHandler(enabled = toCards || toReview) { back() }

    fun decide(choice: Choice, velocity: Float = 0f) {
        // Asked for now, not from the last frame, so that quick taps never take the same one twice.
        val left = viewModel.state.value.piles.waiting
        val item = left.firstOrNull() ?: return
        cards.send(item, next = left.getOrNull(1), to = choice.direction, velocity = velocity)
        viewModel.decide(item, choice)
    }

    // The card the Album sheet was opened on. Read at the tap, so that a card that has gone on
    // since can't be the one chosen for.
    var albumFor by remember { mutableStateOf<MediaItem?>(null) }
    // Stays filled in while the sheet slides away.
    var albumLast by remember { mutableStateOf<MediaItem?>(null) }
    if (albumFor != null) albumLast = albumFor
    val albumTargets = remember(albumLast, state) {
        albumLast?.let { viewModel.targetsFor(it) }.orEmpty()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Crossfade(
            targetState = isReviewing,
            modifier = Modifier
                .fillMaxSize()
                .background(LocalSkin.current.background),
            animationSpec = Motion.cropControls,
            label = "review",
        ) { reviewing ->
            if (reviewing) {
                ReviewList(
                    trash = toTrash,
                    moves = toMove,
                    isMoving = state.isMoving,
                    isFavorite = { Favorites.keyFor(it) in favorites },
                    onKeep = { viewModel.decide(it, Choice.Keep) },
                    onNext = next@{
                        // The next step comes when the files have moved.
                        if (state.isMoving) return@next
                        // Moves come first; the deletions wait for their own step after them.
                        val allMoves = toMove.values.flatten()
                        if (allMoves.isNotEmpty()) {
                            requestMove(allMoves.take(AlbumMove.MAX_MOVED))
                        } else {
                            requestTrash(toTrash.take(ViewerActions.MAX_TRASHED))
                        }
                    },
                    onBack = { back() },
                )
            } else {
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                        AlbumTitle(
                            title = "Clean up",
                            summary = if (waiting.isEmpty()) "" else "${Labels.count(waiting.size)} left",
                        )
                        if (state.isLoading) return@Column
                        if (isDone) {
                            val hasKept = piles.kept.isNotEmpty()
                            Box(Modifier.weight(1f)) {
                                EmptyState(
                                    text = if (hasKept) "You kept everything here" else "Nothing here yet",
                                    icon = loupeIcon(if (hasKept) R.drawable.ic_check else R.drawable.ic_image),
                                )
                                // Away from where Keep was, for the finger that is still tapping it.
                                if (hasKept) {
                                    PrimaryButton(
                                        text = "Go through them again",
                                        onClick = viewModel::startOver,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(top = 210.dp),
                                    )
                                }
                            }
                        } else {
                            CardStack(
                                state = cards,
                                waiting = waiting,
                                isFavorite = { Favorites.keyFor(it) in favorites },
                                onOpen = onOpenItem,
                                onSwiped = { keep, velocity ->
                                    decide(if (keep) Choice.Keep else Choice.Trash, velocity)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            )
                            Buttons(
                                onDelete = { decide(Choice.Trash) },
                                onUndo = if (state.canUndo) {
                                    { viewModel.undo()?.let(cards::bringBack) }
                                } else {
                                    null
                                },
                                onAlbum = {
                                    // Nothing to move to for an item without a place.
                                    val front = viewModel.state.value.piles.waiting.firstOrNull()
                                    if (front?.place != null) albumFor = front
                                },
                                onKeep = { decide(Choice.Keep) },
                            )
                        }
                    }
                    BackButton { back() }
                    if (hasPending) {
                        val label = if (moving > 0) {
                            "See the ${Labels.items(pending)} to delete or move"
                        } else {
                            "See the ${Labels.items(pending)} to delete"
                        }
                        PillButton(
                            text = Labels.count(pending),
                            icon = loupeIcon(if (moving > 0) R.drawable.ic_check else R.drawable.ic_trash),
                            onClick = { review = Review.Opened },
                            fill = LocalSkin.current.button,
                            ink = LocalSkin.current.text,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(top = 3.dp, end = 16.dp)
                                .semantics { contentDescription = label },
                        )
                    }
                }
            }
        }
        // Over everything on the screen, the review list included.
        AlbumSheet(
            visible = albumFor != null,
            targets = albumTargets,
            current = albumLast?.place,
            onChoose = { place ->
                val chosen = albumFor
                albumFor = null
                val front = viewModel.state.value.piles.waiting.firstOrNull()
                // Only for the card the sheet was opened on, and only while it is still the front one.
                if (chosen != null && front != null && Favorites.keyFor(front) == Favorites.keyFor(chosen)) {
                    decide(Choice.Move(place))
                }
            },
            onDismiss = { albumFor = null },
        )
    }
}

@Composable
private fun Buttons(
    onDelete: () -> Unit,
    onUndo: (() -> Unit)?,
    onAlbum: () -> Unit,
    onKeep: () -> Unit,
) {
    val skin = LocalSkin.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_trash),
            contentDescription = "Delete",
            onClick = onDelete,
            size = 58.dp,
            width = 88.dp,
            iconSize = 24.dp,
            fill = skin.button,
            tint = if (skin.isLight) DeleteRed else DeleteRedOnDark,
        )
        // Keeps its place while there is nothing to undo.
        Box(Modifier.size(48.dp)) {
            if (onUndo != null) {
                PillIconButton(
                    icon = loupeIcon(R.drawable.ic_undo),
                    contentDescription = "Undo",
                    onClick = onUndo,
                    size = 48.dp,
                    fill = skin.button,
                    tint = skin.text,
                )
            }
        }
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_albums),
            contentDescription = "Move to album",
            onClick = onAlbum,
            size = 48.dp,
            fill = skin.button,
            tint = skin.text,
        )
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_check),
            contentDescription = "Keep",
            onClick = onKeep,
            size = 58.dp,
            width = 88.dp,
            iconSize = 24.dp,
            fill = skin.button,
            tint = skin.text,
        )
    }
}

/** Everything chosen for deleting or moving, for a last look. */
@Composable
private fun ReviewList(
    trash: List<MediaItem>,
    moves: Map<FolderPlace, List<MediaItem>>,
    isMoving: Boolean,
    isFavorite: (MediaItem) -> Boolean,
    onKeep: (MediaItem) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val moving = moves.values.sumOf { it.size }
    val nextLabel = when {
        isMoving -> "Moving…"
        moves.isEmpty() -> "Move ${Labels.count(trash.size.coerceAtMost(ViewerActions.MAX_TRASHED))} to trash"
        moves.size == 1 -> "Move ${Labels.count(moving.coerceAtMost(AlbumMove.MAX_MOVED))} to " +
            AlbumName.label(moves.keys.single())
        else -> "Move ${Labels.count(moving.coerceAtMost(AlbumMove.MAX_MOVED))} to albums"
    }
    GlassScreen(
        overlay = {
            BackButton(onBack)
            PrimaryButton(
                text = nextLabel,
                icon = loupeIcon(if (moves.isEmpty()) R.drawable.ic_trash else R.drawable.ic_albums),
                onClick = onNext,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            )
        },
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(105.dp),
            contentPadding = PaddingValues(bottom = 92.dp + bottomInset),
            horizontalArrangement = Arrangement.spacedBy(MosaicLayout.GAP.dp),
            verticalArrangement = Arrangement.spacedBy(MosaicLayout.GAP.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                AlbumTitle(
                    title = if (moves.isEmpty()) "To delete" else "Ready",
                    summary = "Tap one to keep it",
                )
            }
            if (trash.isNotEmpty()) {
                reviewGroup(
                    groupKey = "delete",
                    // The title says it already when there is nothing else.
                    heading = if (moves.isEmpty()) null else "To delete",
                    group = trash,
                    isFavorite = isFavorite,
                    onKeep = onKeep,
                )
            }
            for ((place, group) in moves) {
                reviewGroup(
                    groupKey = "move-${place.volume}-${place.path}",
                    heading = "To ${AlbumName.label(place)}",
                    group = group,
                    isFavorite = isFavorite,
                    onKeep = onKeep,
                )
            }
        }
    }
}

/** A [heading] across the full width, if there is one, then the cells of one group. */
private fun LazyGridScope.reviewGroup(
    groupKey: String,
    heading: String?,
    group: List<MediaItem>,
    isFavorite: (MediaItem) -> Boolean,
    onKeep: (MediaItem) -> Unit,
) {
    if (heading != null) {
        item(key = groupKey, span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = heading,
                style = LoupeType.group,
                color = LocalSkin.current.text,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
                    .semantics { heading() },
            )
        }
    }
    items(group, key = { Favorites.keyFor(it) }) { item ->
        MediaCell(
            item = item,
            onOpen = { onKeep(item) },
            onSelect = { onKeep(item) },
            favorite = isFavorite(item),
            modifier = Modifier
                .animateItem()
                .aspectRatio(1f),
        )
    }
}

private val DeleteRedOnDark = Color(0xFFFF6B60)
