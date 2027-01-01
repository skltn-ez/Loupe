package com.sira.loupe.ui.albums

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.Album
import com.sira.loupe.data.AlbumMerge
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.PrimaryButton
import com.sira.loupe.ui.components.Thumbnail
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.viewer.ViewerSheet

/**
 * Asks which of [picked] albums to keep. [chosenId] is the one to keep, or null when none
 * can be kept. [onMerge] gets the chosen album.
 */
@Composable
fun MergeSheet(
    visible: Boolean,
    picked: List<Album>,
    chosenId: Long?,
    onChoose: (Long) -> Unit,
    onMerge: (Album) -> Unit,
    onDismiss: () -> Unit,
) {
    ViewerSheet(visible = visible, label = "Keep which album?", onDismiss = onDismiss) {
        Text(
            text = "Keep which album?",
            style = LoupeType.sheetTitle,
            color = LocalSkin.current.text,
            modifier = Modifier
                .padding(bottom = 10.dp)
                .semantics { heading() },
        )
        picked.forEach { album ->
            MergeRow(
                album = album,
                reason = AlbumMerge.reasonNotKept(picked, album),
                chosen = album.id == chosenId,
                onChoose = { onChoose(album.id) },
            )
        }
        val target = picked.firstOrNull { it.id == chosenId }
        if (target == null) {
            Text(
                text = "These albums can't be merged.",
                style = LoupeType.row,
                color = LocalSkin.current.quiet,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else {
            val count = AlbumMerge.movedItems(picked, target).size
            Text(
                text = Labels.mergeNote(count, target.name, picked.size),
                style = LoupeType.count,
                color = LocalSkin.current.quiet,
                modifier = Modifier.padding(top = 16.dp),
            )
            PrimaryButton(
                text = "Merge",
                onClick = { onMerge(target) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }
}

/** One album to keep. A radio button for TalkBack; dimmed with its [reason] when it can't be kept. */
@Composable
private fun MergeRow(
    album: Album,
    reason: String?,
    chosen: Boolean,
    onChoose: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val possible = reason == null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (possible) 1f else 0.4f)
            .selectable(
                selected = chosen,
                enabled = possible,
                role = Role.RadioButton,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onChoose,
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val cover = album.cover
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LocalSkin.current.tile),
        ) {
            if (cover != null) {
                Thumbnail(
                    uri = cover.contentUri,
                    contentDescription = null,
                    sharpen = !cover.isVideo,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = album.name,
                style = LoupeType.row,
                color = LocalSkin.current.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = reason ?: Labels.items(album.count),
                style = LoupeType.count,
                color = LocalSkin.current.quiet,
            )
        }
        if (chosen) {
            Icon(
                imageVector = loupeIcon(R.drawable.ic_check),
                contentDescription = null,
                tint = LocalSkin.current.text,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
