package com.sira.loupe.ui.trash

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sira.loupe.R
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.TrashInfo
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.AlbumTitle
import com.sira.loupe.ui.components.BackButton
import com.sira.loupe.ui.components.EmptyState
import com.sira.loupe.ui.components.GlassScreen
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.PrimaryButton
import com.sira.loupe.ui.components.SelectionHeader
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.grid.MosaicLayout
import com.sira.loupe.ui.grid.PhotoMosaic
import com.sira.loupe.ui.grid.rememberMosaic
import com.sira.loupe.ui.rememberTrashRequest
import com.sira.loupe.ui.selection.rememberSelection

/** Trashed items until Android deletes them. Tapping picks items to restore. */
@Composable
fun TrashScreen(
    viewModel: TrashViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded by viewModel.items.collectAsState()
    val items = loaded.orEmpty()
    val (mosaic, rows) = rememberMosaic(items, MosaicLayout::album)
    val selection = rememberSelection(items)
    val restore = rememberTrashRequest(trash = false) {
        selection.clear()
        viewModel.refresh()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    val now = remember(loaded) { System.currentTimeMillis() }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GlassScreen(
        modifier = modifier,
        overlay = {
            if (selection.isActive) {
                SelectionHeader(
                    text = Labels.selected(selection.keys.size),
                    onAll = { selection.toggleAll(items) }.takeIf { selection.keys.size < items.size },
                    onClose = selection::clear,
                )
            } else {
                BackButton(onBack)
            }
            val bottom = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
            if (selection.isActive) {
                PrimaryButton(
                    text = "Restore",
                    onClick = {
                        restore(items.filter { Favorites.keyFor(it) in selection.keys })
                    },
                    modifier = bottom,
                )
            } else if (items.isNotEmpty()) {
                PillLabel(text = "Tap items to restore them", modifier = bottom)
            }
        },
    ) {
        val title = @Composable {
            AlbumTitle(
                title = "Trash",
                summary = loaded?.takeIf { it.isNotEmpty() }?.let(Labels::summary).orEmpty(),
                hidden = selection.isActive,
            )
        }
        when {
            loaded == null -> title()
            items.isEmpty() -> {
                title()
                EmptyState(text = "Trash is empty", icon = loupeIcon(R.drawable.ic_trash))
            }
            else -> PhotoMosaic(
                mosaic = mosaic,
                rows = rows,
                items = items,
                selection = selection,
                bottomSpace = 84.dp + bottomInset,
                onOpen = { item, _ -> selection.toggle(item) },
                note = { item -> TrashInfo.daysLeft(item, now)?.let { Labels.daysLeft(it) } },
                title = title,
            )
        }
    }
}
