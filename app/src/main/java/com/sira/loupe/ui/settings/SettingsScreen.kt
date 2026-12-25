package com.sira.loupe.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sira.loupe.settings.AccentChoice
import com.sira.loupe.settings.LoupeSettings
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.FrostedScreen
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.ScreenHeader
import com.sira.loupe.ui.components.frosted
import com.sira.loupe.ui.components.headerClearance
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.theme.OnAccent
import com.sira.loupe.ui.theme.TextPrimary
import com.sira.loupe.ui.theme.TextSecondary
import com.sira.loupe.ui.viewer.ViewerRotation

private val CardShape = RoundedCornerShape(28.dp)

@Composable
fun SettingsScreen(
    backdropUri: String?,
    hasFullAccess: Boolean,
    onChange: ((LoupeSettings) -> LoupeSettings) -> Unit,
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
    FrostedScreen(
        backdropUri = backdropUri,
        modifier = modifier,
        overlay = { ScreenHeader(title = "Settings", onBack = onBack) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(top = headerClearance(), bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Section("Look") {
                SettingRow(Icons.Outlined.Palette, "Accent") {
                    Choices {
                        AccentChoice.entries.forEach { choice ->
                            AccentDot(
                                choice = choice,
                                selected = choice == settings.accent,
                                onClick = { onChange { it.copy(accent = choice) } },
                            )
                        }
                    }
                }
                SettingRow(Icons.Outlined.GridView, "Photos per row") {
                    Choices {
                        LoupeSettings.PHOTOS_PER_ROW.forEach { count ->
                            ChoicePill(count.toString(), count == settings.photosPerRow) {
                                onChange { it.copy(photosPerRow = count) }
                            }
                        }
                    }
                }
            }
            Section("Viewer") {
                SettingRow(Icons.Outlined.ZoomIn, "Double-tap zoom") {
                    Choices {
                        LoupeSettings.DOUBLE_TAP_ZOOMS.forEach { zoom ->
                            ChoicePill(
                                text = Labels.zoomBadge(zoom).orEmpty(),
                                selected = zoom == settings.doubleTapZoom,
                            ) { onChange { it.copy(doubleTapZoom = zoom) } }
                        }
                    }
                }
                // Three words need the full width.
                SettingRow(Icons.Outlined.ScreenRotation, "Rotation")
                Choices(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                    ViewerRotation.entries.forEach { rotation ->
                        ChoicePill(
                            text = rotation.label,
                            selected = rotation == settings.rotation,
                            modifier = Modifier.weight(1f),
                        ) { onChange { it.copy(rotation = rotation) } }
                    }
                }
            }
            Section("Videos") {
                SwitchRow(Icons.Outlined.PlayArrow, "Play automatically", settings.autoplay) { on ->
                    onChange { it.copy(autoplay = on) }
                }
                SwitchRow(
                    Icons.AutoMirrored.Outlined.VolumeOff,
                    "Start muted",
                    settings.startMuted,
                ) { on -> onChange { it.copy(startMuted = on) } }
                SwitchRow(Icons.Outlined.Loop, "Loop", settings.loop) { on ->
                    onChange { it.copy(loop = on) }
                }
            }
            Section("App") {
                SettingRow(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = "Photo access",
                    detail = if (hasFullAccess) "All photos and videos" else "Some photos and videos",
                ) { PillButton(text = "Manage", onClick = onManageAccess) }
                SettingRow(
                    icon = Icons.Outlined.Delete,
                    title = "Trash",
                    detail = "Restore deleted items",
                ) { PillButton(text = "Open", onClick = onOpenTrash) }
                SettingRow(Icons.Outlined.Info, "Version") {
                    Text(text = version, color = TextSecondary, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        text = title,
        color = TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .padding(start = 18.dp, top = 14.dp, bottom = 8.dp)
            .semantics { heading() },
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .frosted(CardShape)
            .padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextPrimary, fontSize = 15.sp)
            if (detail != null) Text(text = detail, color = TextSecondary, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingRow(
        icon = icon,
        title = title,
        modifier = Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
    ) { PillSwitch(checked) }
}

/** Drawing only; the whole row is the touch target. */
@Composable
private fun PillSwitch(checked: Boolean) {
    val position = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = Motion.switch,
        label = "switch",
    )
    val track by animateColorAsState(
        targetValue = if (checked) Accent else Color.White.copy(alpha = 0.16f),
        label = "switchTrack",
    )
    Box(
        modifier = Modifier
            .size(50.dp, 30.dp)
            .clip(PillShape)
            .background(track)
            .padding(3.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = position.value * 20.dp.toPx() }
                .size(24.dp)
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
private fun Choices(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun ChoicePill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val fill by animateColorAsState(
        targetValue = if (selected) Accent else Color.White.copy(alpha = 0.08f),
        label = "choiceFill",
    )
    Box(
        modifier = modifier
            .pressScale(interactionSource)
            .height(40.dp)
            .frosted(PillShape, fill = fill)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) OnAccent else TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun AccentDot(choice: AccentChoice, selected: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interactionSource)
            .size(44.dp)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = choice.label }
            .then(
                if (selected) Modifier.border(2.dp, Color.White, CircleShape) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(Color(choice.argb), CircleShape),
        )
    }
}
