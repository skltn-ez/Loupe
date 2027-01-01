package com.sira.loupe.ui.cleanup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.AlbumName
import com.sira.loupe.data.FolderPlace
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.PrimaryButton
import com.sira.loupe.ui.components.Thumbnail
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.viewer.ViewerSheet

/** An album the item can go to. [cover] is a photo already in it, if there is one. */
data class AlbumTarget(val place: FolderPlace, val name: String, val cover: MediaItem?, val count: Int)

private val CoverShape = RoundedCornerShape(13.dp)
private val FieldShape = RoundedCornerShape(18.dp)
private val RowMinHeight = 60.dp

/**
 * Lists the albums the item can move to, with "New album" first. Choosing one calls [onChoose]
 * with its place. "New album" asks for a name, and creates or reuses that album on the same
 * storage as [current], the album the item is in now.
 */
@Composable
fun AlbumSheet(
    visible: Boolean,
    targets: List<AlbumTarget>,
    current: FolderPlace?,
    onChoose: (FolderPlace) -> Unit,
    onDismiss: () -> Unit,
) {
    val skin = LocalSkin.current
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    // Each time it opens it starts on the list with no name. Not reset on close, so that it stays
    // the same while it slides away. Not in an effect, which would show the old state for a moment.
    var wasVisible by remember { mutableStateOf(false) }
    if (visible != wasVisible) {
        wasVisible = visible
        if (visible) {
            naming = false
            name = ""
        }
    }

    ViewerSheet(visible = visible, label = "Move to album", onDismiss = onDismiss) {
        // Lambdas, not references to local functions, so that Compose always sees the current state.
        val create: () -> Unit = {
            if (current != null && AlbumName.problem(name) == null) {
                val typed = name.trim()
                // An album that has this name is used, not a second one, even the one it is in now.
                val existing = targets.firstOrNull { it.name.equals(typed, ignoreCase = true) }?.place
                    ?: current.takeIf { AlbumName.label(it).equals(typed, ignoreCase = true) }
                onChoose(existing ?: AlbumName.place(current.volume, typed))
            }
        }

        Row(
            modifier = Modifier.padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (naming) "New album" else "Move to album",
                style = LoupeType.sheetTitle,
                color = skin.text,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            PillIconButton(
                icon = loupeIcon(R.drawable.ic_close),
                contentDescription = "Close",
                onClick = onDismiss,
                tint = skin.text,
                iconSize = 18.dp,
                fill = skin.tile,
            )
        }

        if (!naming) {
            SheetRow(
                title = "New album",
                note = null,
                onClick = {
                    name = ""
                    naming = true
                },
                leading = { AlbumTile(cover = null) },
            )
            targets.forEach { target ->
                SheetRow(
                    title = target.name.ifBlank { AlbumName.label(target.place) },
                    note = Labels.items(target.count),
                    onClick = { onChoose(target.place) },
                    leading = { AlbumTile(cover = target.cover) },
                )
            }
        } else {
            val focus = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(Unit) {
                focus.requestFocus()
                keyboard?.show()
            }
            val problem = AlbumName.problem(name)
            // Keeps the field and button above the keyboard.
            Column(modifier = Modifier.imePadding()) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = LoupeType.row.copy(color = skin.text),
                    cursorBrush = SolidColor(skin.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { create() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(FieldShape)
                                .background(skin.tile)
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (name.isEmpty()) {
                                Text(
                                    text = "Album name",
                                    style = LoupeType.row,
                                    color = skin.quiet,
                                )
                            }
                            inner()
                        }
                    },
                )
                if (!problem.isNullOrEmpty()) {
                    Text(
                        text = problem,
                        style = LoupeType.rowNote,
                        color = skin.quiet,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                    )
                }
                PrimaryButton(
                    text = "Create",
                    onClick = create,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                )
            }
        }
    }
    // Composed after ViewerSheet's own back handler, so that it wins: back goes to the list first.
    BackHandler(enabled = visible && naming) { naming = false }
}

/** One row of the sheet: a [leading] tile, a title over a quieter note. */
@Composable
private fun SheetRow(
    title: String,
    note: String?,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    val skin = LocalSkin.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = LoupeType.row,
                color = skin.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note != null) {
                Text(
                    text = note,
                    style = LoupeType.rowNote,
                    color = skin.quiet,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A 40dp rounded cover photo, or the albums icon on a tile when there is none. */
@Composable
private fun AlbumTile(cover: MediaItem?) {
    val skin = LocalSkin.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CoverShape)
            .background(skin.tile),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            Thumbnail(uri = cover.contentUri, contentDescription = null)
        } else {
            Icon(
                imageVector = loupeIcon(R.drawable.ic_albums),
                contentDescription = null,
                tint = skin.text,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
