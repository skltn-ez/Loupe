package com.sira.loupe.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sira.loupe.settings.LoupeSettings
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.RowCard
import com.sira.loupe.ui.components.pressScale
import com.sira.loupe.ui.theme.ColorSet
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Skin
import com.sira.loupe.ui.theme.ThemeMode

/** Picks the color set, and light, dark or black. */
@Composable
fun AppearanceScreen(
    onChange: ((LoupeSettings) -> LoupeSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalSettings.current
    val skin = LocalSkin.current
    val phoneIsDark = isSystemInDarkTheme()
    SettingsPage(title = "Appearance", onBack = onBack, modifier = modifier) {
        RowCard(
            modifier = Modifier.padding(top = 20.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 20.dp),
        ) {
            val inset = Modifier.padding(horizontal = 4.dp)
            Text("Colours", inset.semantics { heading() }, skin.text, style = LoupeType.row)
            Text(settings.colors.note, inset, skin.quiet, style = LoupeType.rowNote)
            Column(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ColorSet.entries.chunked(3).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { set ->
                            ColorSetCard(
                                set = set,
                                look = set.skin(settings.theme, phoneIsDark),
                                selected = set == settings.colors,
                                onClick = { onChange { it.copy(colors = set) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            Text(
                text = "Light or dark",
                style = LoupeType.row,
                color = skin.text,
                modifier = inset
                    .padding(top = 26.dp, bottom = 12.dp)
                    .semantics { heading() },
            )
            FlowRow(
                modifier = inset.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    ModePill(mode.label, mode == settings.theme) {
                        onChange { it.copy(theme = mode) }
                    }
                }
            }
        }
    }
}

/** A small page in the set's own colors. */
@Composable
private fun ColorSetCard(
    set: ColorSet,
    look: Skin,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val skin = LocalSkin.current
    // Pages that could melt into the card around them get a thin edge.
    val edge = if (!look.isLight || set == ColorSet.Ink) EdgeColor else Color.Transparent
    Column(
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.95f)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    2.5.dp,
                    if (selected) skin.primary else Color.Transparent,
                    RoundedCornerShape(25.dp),
                )
                .padding(5.dp)
                .height(84.dp)
                .background(look.background, RoundedCornerShape(20.dp))
                .border(1.dp, edge, RoundedCornerShape(20.dp))
                .padding(9.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(look.card, RoundedCornerShape(12.dp))
                    .padding(horizontal = 9.dp, vertical = 10.dp),
            ) {
                Bar(look.text, Modifier.fillMaxWidth(0.72f).height(6.dp))
                Spacer(Modifier.height(6.dp))
                Bar(look.quiet, Modifier.fillMaxWidth(0.46f).height(5.dp))
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Bar(look.primary, Modifier.size(34.dp, 18.dp))
                    Bar(look.accent, Modifier.size(18.dp))
                }
            }
        }
        Text(
            text = set.label,
            style = LoupeType.count,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = skin.text,
        )
    }
}

private val EdgeColor = Color(0x4D80848E)

@Composable
private fun Bar(color: Color, modifier: Modifier) {
    Box(modifier.background(color, PillShape))
}

@Composable
private fun ModePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val skin = LocalSkin.current
    val fill by animateColorAsState(if (selected) skin.primary else skin.tile, label = "modeFill")
    Box(
        modifier = Modifier
            .pressScale(interactionSource)
            .height(44.dp)
            .clip(PillShape)
            .background(fill)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = LoupeType.button,
            color = if (selected) skin.onPrimary else skin.text,
            maxLines = 1,
        )
    }
}
