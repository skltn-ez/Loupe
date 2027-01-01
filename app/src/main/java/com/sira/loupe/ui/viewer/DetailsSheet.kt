package com.sira.loupe.ui.viewer

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.Album
import com.sira.loupe.data.FileFacts
import com.sira.loupe.data.MediaGrouper
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.TimelineGrouper
import com.sira.loupe.data.loadFileFacts
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.IconRow
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlin.math.min
import kotlin.math.roundToInt

/** Panel that slides up from the bottom of the viewer. Drag it down to close it. */
@Composable
fun ViewerSheet(
    visible: Boolean,
    label: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    // How far the card is dragged down, in px. Back to 0 only when shown again, so a
    // closing sheet does not jump up.
    var pulled by remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) pulled = 0f
    }
    val density = LocalDensity.current
    val closeDistance = with(density) { 96.dp.toPx() }
    val closeVelocity = with(density) { 800.dp.toPx() }
    val dragDown = remember(onDismiss, closeDistance, closeVelocity) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // A scroll up takes the sheet back up before the content moves.
                if (pulled <= 0f || available.y >= 0f) return Offset.Zero
                val back = min(-available.y, pulled)
                pulled -= back
                return Offset(0f, -back)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // Content already at its top: the leftover drag moves the sheet down.
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                pulled += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled <= 0f) return Velocity.Zero
                if (pulled > closeDistance || available.y > closeVelocity) {
                    onDismiss()
                } else {
                    settle.snapTo(pulled)
                    settle.animateTo(0f, Motion.cardBack) { pulled = value }
                }
                return available
            }
        }
    }
    AnimatedVisibility(visible, enter = Motion.fadeEnter, exit = Motion.fadeExit) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = "Close",
                    onClick = onDismiss,
                ),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .animateEnterExit(enter = Motion.sheetEnter, exit = Motion.sheetExit)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .offset { IntOffset(0, pulled.roundToInt()) }
                    .clip(RoundedCornerShape(36.dp))
                    .background(LocalSkin.current.card)
                    // Taps on the sheet itself don't close it.
                    .pointerInput(Unit) { detectTapGestures {} }
                    .semantics { paneTitle = label }
                    // Outside the scroll, so it sees the drag once the content is at its top.
                    .nestedScroll(dragDown)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 20.dp),
                content = {
                    GrabHandle()
                    content()
                },
            )
        }
    }
}

/** A small bar at the top of the sheet, to show it can be dragged. Takes 10.dp with its gap. */
@Composable
private fun ColumnScope.GrabHandle() {
    Box(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .size(width = 36.dp, height = 4.dp)
            .clip(CircleShape)
            .background(LocalSkin.current.text.copy(alpha = 0.35f)),
    )
    Spacer(Modifier.height(6.dp))
}

/** When it was taken, its file name, its size and its album. */
@Composable
fun DetailsSheet(
    item: MediaItem?,
    /** The decoder's size for a video, which can be right where the library is not. */
    shownSize: Size?,
    onDismiss: () -> Unit,
    /** Opens the album by its id. Null where there are no albums to go to. */
    onOpenAlbum: ((Long) -> Unit)?,
) {
    // Stays filled in while the sheet slides away.
    var last by remember { mutableStateOf(item) }
    if (item != null) last = item
    ViewerSheet(visible = item != null, label = "Details", onDismiss = onDismiss) {
        val shown = last ?: return@ViewerSheet
        val context = LocalContext.current
        val file by produceState<FileFacts?>(null, shown.contentUri) {
            value = loadFileFacts(context, shown.contentUri)
        }
        Row(
            modifier = Modifier.padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Details",
                style = LoupeType.sheetTitle,
                color = LocalSkin.current.text,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            PillIconButton(
                icon = loupeIcon(R.drawable.ic_close),
                contentDescription = "Close details",
                onClick = onDismiss,
                tint = LocalSkin.current.text,
                iconSize = 18.dp,
                fill = LocalSkin.current.tile,
            )
        }
        if (shown.inLibrary) {
            Fact(R.drawable.ic_calendar, takenLabel(shown), if (shown.isVideo) "Recorded" else "Taken")
        }
        Fact(R.drawable.ic_image, file?.name ?: if (file == null) "" else "Unknown", "File name")
        val width = shownSize?.width?.roundToInt() ?: shown.width
        val height = shownSize?.height?.roundToInt() ?: shown.height
        Fact(
            icon = R.drawable.ic_size,
            title = if (width > 0 && height > 0) Labels.pixels(width, height) else "Unknown size",
            note = listOfNotNull(
                file?.sizeBytes?.let { Labels.fileSize(it) },
                shown.durationMs.takeIf { shown.isVideo && it > 0 }
                    ?.let { "${MediaGrouper.formatDuration(it)} long" },
            ).joinToString(", "),
        )
        val bucketId = shown.bucketId
        shown.bucketName?.let { name ->
            Fact(
                icon = R.drawable.ic_albums,
                title = name,
                note = "Album",
                onClick = if (onOpenAlbum != null && bucketId != null) {
                    { onOpenAlbum(bucketId) }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun Fact(
    @DrawableRes icon: Int,
    title: String,
    note: String,
    onClick: (() -> Unit)? = null,
) {
    IconRow(
        icon = loupeIcon(icon),
        title = title,
        note = note,
        modifier = if (onClick != null) {
            Modifier
                .clip(RoundedCornerShape(13.dp))
                .clickable(role = Role.Button, onClickLabel = "Open album", onClick = onClick)
        } else {
            Modifier
        },
        contentPadding = PaddingValues(vertical = 8.dp),
        trailing = {
            if (onClick != null) {
                Icon(
                    imageVector = loupeIcon(R.drawable.ic_next),
                    contentDescription = null,
                    tint = LocalSkin.current.quiet,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    )
}

@Composable
private fun takenLabel(item: MediaItem): String {
    val context = LocalContext.current
    return remember(item) {
        val taken = MediaGrouper.effectiveTimestamp(item)
        val zone = ZoneId.systemDefault()
        val day = TimelineGrouper.dayLabel(
            Instant.ofEpochMilli(taken).atZone(zone).toLocalDate(),
            LocalDate.now(zone),
        )
        "$day, ${DateFormat.getTimeFormat(context).format(Date(taken))}"
    }
}
