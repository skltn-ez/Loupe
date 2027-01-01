package com.sira.loupe.ui.viewer

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillIconButton
import com.sira.loupe.ui.components.PillLabel
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.settings.rotationIcon
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.viewer.frame.FrameView
import com.sira.loupe.ui.viewer.frame.VideoFrameState
import kotlinx.coroutines.delay
import me.saket.telephoto.zoomable.ZoomableState

/** Back, how far you zoomed, the video's frame lock and sound, and rotation. */
@Composable
fun TopControls(
    zoomState: ZoomableState?,
    zoomed: Boolean,
    frame: VideoFrameState?,
    rotation: ViewerRotation,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onOpenLockMenu: () -> Unit,
    onBackToFrame: () -> Unit,
    onRotate: () -> Unit,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    onToggleMute: (() -> Unit)? = null,
) {
    val onVideo = frame != null
    val canReturn = frame?.locked != null && (zoomed || frame.view == FrameView.Whole)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            // Icons without a pill line up with the screen edge by themselves.
            .padding(horizontal = if (onVideo) 6.dp else 16.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillIconButton(
            icon = loupeIcon(R.drawable.ic_back),
            contentDescription = "Back",
            onClick = onBack,
            size = TopHeight,
            iconSize = 22.dp,
        )
        val isLocked = frame?.view == FrameView.Locked
        when {
            zoomed && zoomState != null -> if (!canReturn) ZoomPill(zoomState)
            isLocked -> PillButton(
                text = "Locked",
                icon = loupeIcon(R.drawable.ic_lock),
                onClick = onOpenLockMenu,
                height = TopHeight,
            )
        }
        if (canReturn) {
            PillButton(
                text = "Back to frame",
                icon = loupeIcon(R.drawable.ic_lock),
                onClick = onBackToFrame,
                height = TopHeight,
            )
        } else if (zoomed && frame != null) {
            PillButton(
                text = "Lock",
                icon = loupeIcon(R.drawable.ic_lock),
                onClick = onLock,
                height = TopHeight,
            )
        }
        Spacer(Modifier.weight(1f))
        if (onToggleMute != null) {
            PillIconButton(
                icon = loupeIcon(if (muted) R.drawable.ic_muted else R.drawable.ic_sound),
                contentDescription = if (muted) "Unmute" else "Mute",
                onClick = onToggleMute,
                size = TopHeight,
                iconSize = 22.dp,
            )
        }
        // A zoomed video needs the room for its zoom and lock pills.
        if (!zoomed || frame == null) {
            PillIconButton(
                icon = rotationIcon(rotation),
                contentDescription = "Rotation, ${rotation.label}",
                onClick = onRotate,
                size = TopHeight,
                iconSize = 22.dp,
            )
        }
    }
}

/** Reads the zoom here so that a pinch only redraws this pill. */
@Composable
private fun ZoomPill(zoomState: ZoomableState) {
    val zoom = zoomState.contentTransformation
        .takeIf { it.isSpecified }
        ?.let { Labels.zoomBadge(it.scaleMetadata.userZoom) }
    PillLabel(
        text = zoom ?: "1×",
        icon = loupeIcon(R.drawable.ic_zoom),
        height = TopHeight,
        contentPadding = PaddingValues(start = 13.dp, end = 16.dp),
    )
}

data class ViewerToast(val text: String, @DrawableRes val icon: Int)

/** A short note under the top controls that leaves by itself. */
@Composable
fun BoxScope.ViewerToastPill(toast: ViewerToast?, onGone: () -> Unit) {
    val currentOnGone by rememberUpdatedState(onGone)
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(TOAST_MS)
            currentOnGone()
        }
    }
    var last by remember { mutableStateOf(toast) }
    if (toast != null) last = toast
    AnimatedVisibility(
        visible = toast != null,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 65.dp),
        enter = Motion.fadeEnter + Motion.controlsTopEnter,
        exit = Motion.fadeExit + Motion.controlsTopExit,
    ) {
        val shown = last ?: return@AnimatedVisibility
        PillLabel(
            text = shown.text,
            icon = loupeIcon(shown.icon),
            height = 40.dp,
            contentPadding = PaddingValues(start = 13.dp, end = 16.dp),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

private val TopHeight = 48.dp

private const val TOAST_MS = 2_600L
