package com.sira.loupe.ui.trash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.TrashInfo
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.FrostedScreen
import com.sira.loupe.ui.components.MediaCell
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.ScreenHeader
import com.sira.loupe.ui.components.headerClearance
import com.sira.loupe.ui.rememberTrashRequest
import com.sira.loupe.ui.selection.dragToSelect
import com.sira.loupe.ui.selection.rememberSelection
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.LocalSettings

/** Trashed items until Android deletes them. Tapping picks items to restore. */
@Composable
fun TrashScreen(
    viewModel: TrashViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded by viewModel.items.collectAsState()
    val items = loaded.orEmpty()
    val gridState = rememberLazyGridState()
    val selection = rememberSelection(items)
    val restore = rememberTrashRequest(trash = false) {
        selection.clear()
        viewModel.refresh()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    val now = remember(loaded) { System.currentTimeMillis() }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    FrostedScreen(
        backdropUri = items.firstOrNull()?.contentUri,
        modifier = modifier,
        overlay = {
            if (selection.isActive) {
                ScreenHeader(
                    title = Labels.selected(selection.keys.size),
                    onClose = selection::clear,
                )
            } else {
                ScreenHeader(
                    title = "Trash",
                    count = loaded?.let { Labels.items(it.size) },
                    countIcon = Icons.Outlined.Delete,
                    onBack = onBack,
                )
            }
            val bottom = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
            if (selection.isActive) {
                PillButton(
                    text = "Restore",
                    icon = Icons.Outlined.Restore,
                    primary = true,
                    onClick = {
                        restore(items.filter { Favorites.keyFor(it) in selection.keys })
                    },
                    modifier = bottom,
                )
            } else if (items.isNotEmpty()) {
                PillLabel(
                    text = "Tap items to restore them",
                    height = 44.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = bottom,
                )
            }
        },
    ) {
        when {
            loaded == null -> CircularProgressIndicator(
                color = Accent,
                modifier = Modifier.align(Alignment.Center),
            )
            items.isEmpty() -> EmptyState(text = "Trash is empty", icon = Icons.Outlined.Delete)
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(LocalSettings.current.photosPerRow),
                contentPadding = PaddingValues(
                    start = 2.dp,
                    top = headerClearance(),
                    end = 2.dp,
                    bottom = 84.dp + bottomInset,
                ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .dragToSelect(gridState, selection) { position ->
                        items.getOrNull(position)?.let(Favorites::keyFor)
                    },
            ) {
                items(items, key = Favorites::keyFor) { item ->
                    MediaCell(
                        item = item,
                        onOpen = { selection.toggle(item) },
                        onSelect = { selection.toggle(item) },
                        modifier = Modifier.animateItem(),
                        selected = selection.selectedOrNull(item),
                        note = TrashInfo.daysLeft(item, now)?.let { Labels.daysLeft(it) },
                    )
                }
            }
        }
    }
}
