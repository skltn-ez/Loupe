package com.sira.loupe.ui.viewer

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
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
import kotlin.math.roundToInt

/** Panel that slides up from the bottom of the viewer. */
@Composable
fun ViewerSheet(
    visible: Boolean,
    label: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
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
                    .clip(RoundedCornerShape(36.dp))
                    .background(LocalSkin.current.card)
                    // Taps on the sheet itself don't close it.
                    .pointerInput(Unit) { detectTapGestures {} }
                    .semantics { paneTitle = label }
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 20.dp),
                content = content,
            )
        }
    }
}

/** When it was taken, its file name, its size and its album. */
@Composable
fun DetailsSheet(
    item: MediaItem?,
    /** The decoder's size for a video, which can be right where the library is not. */
    shownSize: Size?,
    onDismiss: () -> Unit,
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
        shown.bucketName?.let { Fact(R.drawable.ic_albums, it, "Album") }
    }
}

@Composable
private fun Fact(@DrawableRes icon: Int, title: String, note: String) {
    IconRow(
        icon = loupeIcon(icon),
        title = title,
        note = note,
        contentPadding = PaddingValues(vertical = 8.dp),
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
