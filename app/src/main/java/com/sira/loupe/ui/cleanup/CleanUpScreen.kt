package com.sira.loupe.ui.cleanup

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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sira.loupe.R
import com.sira.loupe.data.Favorites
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
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.Motion

/** Whether what is about to go to the trash is on screen, and what opened it. */
private enum class Review { Closed, Opened, OnTheWayOut }

/**
 * Goes through a grid's items one by one: right to keep, left to delete. Nothing is trashed
 * before the list of those to delete has been seen and Android has asked.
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
    val (waiting, toTrash) = state.piles
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    val cards = rememberCardStackState()
    var review by rememberSaveable { mutableStateOf(Review.Closed) }
    LaunchedEffect(state.isLoading, toTrash.isEmpty()) {
        if (!state.isLoading && toTrash.isEmpty()) review = Review.Closed
    }
    // After the last card there is only the list left.
    val isDone = waiting.isEmpty() && cards.leaving.isEmpty()
    val isReviewing = toTrash.isNotEmpty() && (review != Review.Closed || isDone)

    val requestTrash = rememberTrashRequest(trash = true) { trashed ->
        val isLeaving = review == Review.OnTheWayOut
        review = Review.Closed
        viewModel.onTrashed(trashed)
        if (isLeaving) onBack()
    }

    val toCards = isReviewing && review == Review.Opened && waiting.isNotEmpty()
    val toReview = !isReviewing && toTrash.isNotEmpty()
    // Lambdas below, not ::back or ::decide: those count as equal even after what they use has
    // changed, so Compose would hold on to the first one.
    fun back() = when {
        toCards -> review = Review.Closed
        toReview -> review = Review.OnTheWayOut
        else -> onBack()
    }
    BackHandler(enabled = toCards || toReview) { back() }

    fun decide(keep: Boolean, velocity: Float = 0f) {
        // Asked for now, not from the last frame, so that quick taps never take the same one twice.
        val left = viewModel.state.value.piles.waiting
        val item = left.firstOrNull() ?: return
        cards.send(item, next = left.getOrNull(1), keep, velocity)
        viewModel.decide(item, keep)
    }

    Crossfade(
        targetState = isReviewing,
        modifier = modifier
            .fillMaxSize()
            .background(LocalSkin.current.background),
        animationSpec = Motion.cropControls,
        label = "review",
    ) { reviewing ->
        if (reviewing) {
            ReviewList(
                items = toTrash,
                isFavorite = { Favorites.keyFor(it) in favorites },
                onKeep = { viewModel.decide(it, keep = true) },
                onTrash = { requestTrash(toTrash.take(ViewerActions.MAX_TRASHED)) },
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
                        val hasKept = state.piles.kept.isNotEmpty()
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
                            onSwiped = { keep, velocity -> decide(keep, velocity) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        )
                        Buttons(
                            onDelete = { decide(keep = false) },
                            onUndo = if (state.canUndo) {
                                { viewModel.undo()?.let(cards::bringBack) }
                            } else {
                                null
                            },
                            onKeep = { decide(keep = true) },
                        )
                    }
                }
                BackButton { back() }
                if (toTrash.isNotEmpty()) {
                    val label = "See the ${Labels.items(toTrash.size)} to delete"
                    PillButton(
                        text = Labels.count(toTrash.size),
                        icon = loupeIcon(R.drawable.ic_trash),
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
}

@Composable
private fun Buttons(onDelete: () -> Unit, onUndo: (() -> Unit)?, onKeep: () -> Unit) {
    val skin = LocalSkin.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_trash),
            contentDescription = "Delete",
            onClick = onDelete,
            size = 58.dp,
            width = 104.dp,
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
            icon = loupeIcon(R.drawable.ic_check),
            contentDescription = "Keep",
            onClick = onKeep,
            size = 58.dp,
            width = 104.dp,
            iconSize = 24.dp,
            fill = skin.button,
            tint = skin.text,
        )
    }
}

/** Everything chosen for deletion, for a last look. */
@Composable
private fun ReviewList(
    items: List<MediaItem>,
    isFavorite: (MediaItem) -> Boolean,
    onKeep: (MediaItem) -> Unit,
    onTrash: () -> Unit,
    onBack: () -> Unit,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GlassScreen(
        overlay = {
            BackButton(onBack)
            val count = items.size.coerceAtMost(ViewerActions.MAX_TRASHED)
            PrimaryButton(
                text = "Move ${Labels.count(count)} to trash",
                icon = loupeIcon(R.drawable.ic_trash),
                onClick = onTrash,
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
                AlbumTitle(title = "To delete", summary = "Tap one to keep it")
            }
            items(items, key = { Favorites.keyFor(it) }) { item ->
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
    }
}

private val DeleteRedOnDark = Color(0xFFFF6B60)
