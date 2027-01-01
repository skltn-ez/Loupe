package com.sira.loupe.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sira.loupe.R
import com.sira.loupe.data.MediaItem
import com.sira.loupe.settings.LoupeSettings
import com.sira.loupe.settings.PhotoSize
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.BackButton
import com.sira.loupe.ui.components.FrostState
import com.sira.loupe.ui.components.IconRow
import com.sira.loupe.ui.components.LocalFrost
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.RowGroup
import com.sira.loupe.ui.components.Segments
import com.sira.loupe.ui.components.Thumbnail
import com.sira.loupe.ui.components.TileShape
import com.sira.loupe.ui.components.frostSource
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.components.photoEdge
import com.sira.loupe.ui.components.topEdgeFade
import com.sira.loupe.ui.grid.MosaicLayout
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.viewer.ViewerRotation

/**
 * [recent] are the newest photos, for the two previews. [hiddenAlbums] is how many albums
 * Pictures and Videos leave out.
 */
@Composable
fun SettingsScreen(
    recent: List<MediaItem>,
    hiddenAlbums: Int,
    hasFullAccess: Boolean,
    onChange: ((LoupeSettings) -> LoupeSettings) -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenEssentialAlbums: () -> Unit,
    onManageAccess: () -> Unit,
    onOpenTrash: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalSettings.current
    val context = LocalContext.current
    val version = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    SettingsPage(title = "Settings", onBack = onBack, modifier = modifier) {
        RowGroup("Look") {
            LinkRow(
                icon = loupeIcon(R.drawable.ic_theme),
                title = "Appearance",
                note = "${settings.colors.label} colours, ${settings.theme.summary}",
                onClick = onOpenAppearance,
            )
        }
        RowGroup("Photos") {
            LinkRow(
                icon = loupeIcon(R.drawable.ic_image),
                title = "Essential albums",
                note = Labels.hiddenAlbums(hiddenAlbums),
                onClick = onOpenEssentialAlbums,
            )
            IconRow(loupeIcon(R.drawable.ic_albums), "Photo size", settings.photoSize.label)
            PhotoSizePreview(recent.drop(1), settings.photoSize) { size ->
                onChange { it.copy(photoSize = size) }
            }
            IconRow(
                loupeIcon(R.drawable.ic_zoom),
                "Double-tap zoom",
                "${Labels.zoomBadge(settings.doubleTapZoom)} when you double-tap",
            )
            ZoomPreview(recent.firstOrNull { !it.isVideo }, settings.doubleTapZoom) { zoom ->
                onChange { it.copy(doubleTapZoom = zoom) }
            }
            IconRow(rotationIcon(settings.rotation), "Rotation", settings.rotation.label) {
                Segments(
                    count = ViewerRotation.entries.size,
                    selected = settings.rotation.ordinal,
                    onSelect = { index ->
                        onChange { it.copy(rotation = ViewerRotation.entries[index]) }
                    },
                    cellWidth = 46.dp,
                    track = LocalSkin.current.tile,
                    pill = LocalSkin.current.primary,
                    label = { ViewerRotation.entries[it].label },
                ) { index, selected ->
                    Icon(
                        imageVector = rotationIcon(ViewerRotation.entries[index]),
                        contentDescription = null,
                        tint = if (selected) LocalSkin.current.onPrimary else LocalSkin.current.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        RowGroup("Videos") {
            SwitchRow(
                loupeIcon(R.drawable.ic_play),
                "Play automatically",
                if (settings.autoplay) "When you open a video" else "Tap play to start",
                settings.autoplay,
            ) { on -> onChange { it.copy(autoplay = on) } }
            SwitchRow(
                loupeIcon(R.drawable.ic_muted),
                "Start muted",
                if (settings.startMuted) "Sound off at first" else "Sound on",
                settings.startMuted,
            ) { on -> onChange { it.copy(startMuted = on) } }
            SwitchRow(
                loupeIcon(R.drawable.ic_loop),
                "Loop",
                if (settings.loop) "Starts over at the end" else "Stops at the end",
                settings.loop,
            ) { on -> onChange { it.copy(loop = on) } }
            FloatingRow()
        }
        RowGroup("App") {
            LinkRow(
                icon = loupeIcon(R.drawable.ic_image),
                title = "Photo access",
                note = if (hasFullAccess) "All photos and videos" else "Some photos and videos",
                onClick = onManageAccess,
            )
            LinkRow(
                icon = loupeIcon(R.drawable.ic_trash),
                title = "Trash",
                note = "Restore deleted items",
                onClick = onOpenTrash,
            )
            IconRow(loupeIcon(R.drawable.ic_info), "Version", version)
        }
    }
}

/** Opens Android's page for the permission that Loupe's own floating video needs. */
@Composable
private fun FloatingRow() {
    val context = LocalContext.current
    var isAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isAllowed = Settings.canDrawOverlays(context)
    }
    LinkRow(
        icon = loupeIcon(R.drawable.ic_mini),
        title = "Float over other apps",
        note = if (isAllowed) "With Loupe's own buttons" else "Allow for Loupe's own buttons",
        onClick = {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.fromParts("package", context.packageName, null),
                ),
            )
        },
    )
}

/** A scrolling page with its title beside the floating back button. */
@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LocalSkin.current.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .topEdgeFade { scroll.value.toFloat() }
                .verticalScroll(scroll)
                .statusBarsPadding()
                .padding(top = 3.dp, bottom = 32.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = title,
                style = LoupeType.pageTitle,
                color = LocalSkin.current.text,
                modifier = Modifier
                    .padding(start = 74.dp, end = 16.dp)
                    .semantics { heading() },
            )
            content()
        }
        BackButton(onBack)
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, note: String, onClick: () -> Unit) {
    IconRow(
        icon = icon,
        title = title,
        note = note,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(
            imageVector = loupeIcon(R.drawable.ic_next),
            contentDescription = null,
            tint = LocalSkin.current.quiet,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun SwitchRow(
    icon: ImageVector,
    title: String,
    note: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    IconRow(
        icon = icon,
        title = title,
        note = note,
        modifier = Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
    ) { LoupeSwitch(checked) }
}

/** Drawing only; the whole row is the touch target. */
@Composable
internal fun LoupeSwitch(checked: Boolean) {
    val skin = LocalSkin.current
    val position = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = Motion.switch,
        label = "switch",
    )
    val track by animateColorAsState(if (checked) skin.accent else skin.off, label = "switchTrack")
    Box(
        modifier = Modifier
            .size(56.dp, 34.dp)
            .background(track, PillShape)
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = position.value * 22.dp.toPx() }
                .size(26.dp)
                .background(if (checked) skin.knob else Color.White, CircleShape),
        )
    }
}

private val PreviewHeight = 190.dp
private val Glide = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)

/** Photos behind a glass control. */
@Composable
private fun Preview(
    control: @Composable () -> Unit,
    photos: @Composable BoxScope.() -> Unit,
) {
    val frost = remember { FrostState() }
    Box(
        modifier = Modifier
            .padding(start = 8.dp, top = 2.dp, end = 8.dp, bottom = 6.dp)
            .fillMaxWidth()
            .height(PreviewHeight)
            .clip(RoundedCornerShape(20.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .frostSource(frost)
                .background(LocalSkin.current.tile),
            content = photos,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        ) {
            CompositionLocalProvider(LocalFrost provides frost, content = control)
        }
    }
}

@Composable
private fun PhotoSizePreview(
    items: List<MediaItem>,
    size: PhotoSize,
    onChange: (PhotoSize) -> Unit,
) {
    Preview(
        control = {
            Segments(
                count = PhotoSize.entries.size,
                selected = size.ordinal,
                onSelect = { onChange(PhotoSize.entries[it]) },
                cellWidth = 64.dp,
                label = { PhotoSize.entries[it].label },
            ) { index, _ -> SegmentText(PhotoSize.entries[index].short) }
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
            val rows = remember(items, size, maxWidth) {
                MosaicLayout.rows(items, maxWidth.value, size)
            }
            var top = 0f
            rows.forEach { row ->
                row.tiles.forEach { tile ->
                    key(tile.item.contentUri) {
                        val bounds by animateRectAsState(
                            Rect(Offset(tile.x, top), Size(tile.width, tile.height)),
                            tween(320, easing = Glide),
                            label = "previewTile",
                        )
                        Box(
                            Modifier
                                .offset(bounds.left.dp, bounds.top.dp)
                                .wrapContentSize(Alignment.TopStart, unbounded = true)
                                .size(bounds.width.dp, bounds.height.dp)
                                .clip(TileShape)
                                .photoEdge(),
                        ) { Thumbnail(tile.item.contentUri, contentDescription = null) }
                    }
                }
                top += row.height + MosaicLayout.GAP
            }
        }
    }
}

@Composable
private fun ZoomPreview(photo: MediaItem?, zoom: Float, onChange: (Float) -> Unit) {
    val scale = animateFloatAsState(zoom, tween(320, easing = Glide), label = "previewZoom")
    val zooms = LoupeSettings.DOUBLE_TAP_ZOOMS
    Preview(
        control = {
            Segments(
                count = zooms.size,
                selected = zooms.indexOf(zoom),
                onSelect = { onChange(zooms[it]) },
                cellWidth = 64.dp,
                label = { Labels.zoomBadge(zooms[it]).orEmpty() },
            ) { index, _ -> SegmentText(Labels.zoomBadge(zooms[index]).orEmpty()) }
        },
    ) {
        if (photo != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        transformOrigin = TransformOrigin(0.62f, 0.46f)
                    },
            ) { Thumbnail(photo.contentUri, contentDescription = null) }
        }
    }
}

@Composable
private fun SegmentText(text: String) {
    // The cell around it already says its label.
    Text(
        text = text,
        style = LoupeType.button,
        color = LocalSkin.current.glassInk,
        modifier = Modifier.clearAndSetSemantics {},
    )
}

@Composable
fun rotationIcon(rotation: ViewerRotation): ImageVector = loupeIcon(rotationIconId(rotation))

@DrawableRes
fun rotationIconId(rotation: ViewerRotation): Int =
    when (rotation) {
        ViewerRotation.Auto -> R.drawable.ic_auto
        ViewerRotation.Portrait -> R.drawable.ic_portrait
        ViewerRotation.Landscape -> R.drawable.ic_landscape
    }
