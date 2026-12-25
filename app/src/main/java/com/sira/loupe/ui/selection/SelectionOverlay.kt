package com.sira.loupe.ui.selection

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sira.loupe.LoupeApp
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.rememberTrashRequest
import com.sira.loupe.ui.shareMedia
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.viewer.ViewerActionBar

/** The selection of the current screen, let go of when [items] no longer has it. */
@Composable
fun rememberSelection(items: List<MediaItem>): SelectionViewModel {
    val context = LocalContext.current
    val selection: SelectionViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SelectionViewModel((context.applicationContext as LoupeApp).repository)
            }
        },
    )
    LaunchedEffect(items) { selection.keepOnly(items) }
    BackHandler(enabled = selection.isActive, onBack = selection::clear)
    return selection
}

/** Share, favorite and trash for the picked [items]. [onTrashed] reloads the grid. */
@Composable
fun BoxScope.SelectionActions(
    selection: SelectionViewModel,
    items: List<MediaItem>,
    onTrashed: () -> Unit,
) {
    val context = LocalContext.current
    val favoriteKeys by selection.favoriteKeys.collectAsState()
    val requestTrash = rememberTrashRequest(trash = true) { trashed ->
        selection.setFavorite(trashed, false)
        selection.clear()
        onTrashed()
    }
    fun picked() = items.filter { Favorites.keyFor(it) in selection.keys }

    AnimatedVisibility(
        visible = selection.isActive,
        modifier = Modifier.fillMaxSize(),
        enter = Motion.fadeEnter,
        exit = Motion.fadeExit,
    ) {
        Box(Modifier.fillMaxSize()) {
            val allFavorites = selection.isActive && favoriteKeys.containsAll(selection.keys)
            ViewerActionBar(
                isFavorite = allFavorites,
                onShare = { picked().takeIf { it.isNotEmpty() }?.let { shareMedia(context, it) } },
                onFavorite = {
                    selection.setFavorite(picked(), !allFavorites)
                    selection.clear()
                },
                onTrash = { requestTrash(picked()) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            )
        }
    }
}
