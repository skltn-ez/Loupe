package com.sira.loupe.ui.components

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType

/** Space a screen leaves at its top for the row of floating buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun headerClearance(): Dp =
    WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding() + 60.dp

/**
 * A plain screen. Glass in [overlay] blurs whatever [content] shows behind it; glass
 * inside [content] gets no blur.
 */
@Composable
fun GlassScreen(
    modifier: Modifier = Modifier,
    background: Color = LocalSkin.current.background,
    /** Passed in where glass outside this screen blurs it too. */
    frost: FrostState = remember { FrostState() },
    /** Plain pills in [overlay] in place of glass. */
    plate: Plate? = null,
    /** Read while drawing, to fade all of [overlay]. */
    overlayAlpha: () -> Float = { 1f },
    overlay: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalFrost provides null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .frostSource(frost)
                    .background(background),
                content = content,
            )
        }
        CompositionLocalProvider(LocalFrost provides frost, LocalPlate provides plate) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = overlayAlpha() },
                content = overlay,
            )
        }
    }
}

/**
 * Room for the status bar, also while a video above hides it. Otherwise a page would jump when
 * the bar comes back on the way out of the viewer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Modifier.belowStatusBar(): Modifier =
    windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)

/** Big title of a tab with what is in it; scrolls away with the content. */
@Composable
fun TabTitle(
    title: String,
    summary: String,
    onOpenSettings: () -> Unit,
    /** While the selection header is in its place. */
    hidden: Boolean = false,
    /** Null leaves its button out. */
    onCleanUp: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .hiddenIf(hidden)
            .fillMaxWidth()
            .belowStatusBar()
            .padding(start = 16.dp, top = 9.dp, end = 3.dp, bottom = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = LoupeType.tabTitle,
                color = LocalSkin.current.text,
                modifier = Modifier.semantics { heading() },
            )
            Text(text = summary, style = LoupeType.count, color = LocalSkin.current.quiet)
        }
        if (onCleanUp != null) TitleButton(R.drawable.ic_cards, "Clean up", onCleanUp)
        TitleButton(R.drawable.ic_gear, "Settings", onOpenSettings)
    }
}

/** An icon at the end of a title, without a pill of its own. */
@Composable
private fun TitleButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    PillIconButton(
        icon = loupeIcon(icon),
        contentDescription = label,
        onClick = onClick,
        // Level with the title.
        modifier = Modifier.offset(y = (-5).dp),
        size = 48.dp,
        iconSize = 22.dp,
        tint = LocalSkin.current.text,
        fill = Color.Transparent,
    )
}

/** Title of an album or the trash, beside the floating back button. */
@Composable
fun AlbumTitle(
    title: String,
    summary: String,
    hidden: Boolean = false,
    /** Null leaves its button out. */
    onCleanUp: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .hiddenIf(hidden)
            .fillMaxWidth()
            .belowStatusBar()
            .padding(start = 74.dp, end = if (onCleanUp == null) 16.dp else 3.dp, bottom = 14.dp)
            .heightIn(min = 50.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = LoupeType.albumTitle,
                color = LocalSkin.current.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(text = summary, style = LoupeType.count, color = LocalSkin.current.quiet)
        }
        if (onCleanUp != null) TitleButton(R.drawable.ic_cards, "Clean up", onCleanUp)
    }
}

/** Keeps its space, but can't be seen, tapped or read out. */
private fun Modifier.hiddenIf(hidden: Boolean): Modifier = if (hidden) {
    alpha(0f)
        .clearAndSetSemantics {}
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
} else {
    this
}

/** Floating back button, in the same place on every page. */
@Composable
fun BoxScope.BackButton(onClick: () -> Unit) {
    PillIconButton(
        icon = loupeIcon(R.drawable.ic_back),
        contentDescription = "Back",
        onClick = onClick,
        modifier = Modifier
            .align(Alignment.TopStart)
            .belowStatusBar()
            .padding(start = 16.dp, top = 3.dp),
        tint = LocalSkin.current.text,
        fill = LocalSkin.current.button,
    )
}

/** While items are picked: a way out, how many there are, and a button for all unless [onAll] is null. */
@Composable
fun BoxScope.SelectionHeader(text: String, onAll: (() -> Unit)? = null, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .align(Alignment.TopStart)
            .belowStatusBar()
            .padding(horizontal = 16.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_close),
            contentDescription = "Cancel selection",
            onClick = onClose,
        )
        PillLabel(text = text)
    }
    if (onAll != null) {
        PillButton(
            text = "Select all",
            onClick = onAll,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .belowStatusBar()
                .padding(horizontal = 16.dp, vertical = 3.dp),
        )
    }
}
