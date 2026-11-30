package com.sira.loupe.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sira.loupe.R
import com.sira.loupe.ui.theme.Accent
import com.sira.loupe.ui.theme.TextSecondary

data class LoupeTab(
    val route: String,
    val label: String,
    @DrawableRes val icon: Int,
)

val LoupeTabs = listOf(
    LoupeTab(route = "pictures", label = "Pictures", icon = R.drawable.ic_nav_image),
    LoupeTab(route = "albums", label = "Albums", icon = R.drawable.ic_nav_albums),
    LoupeTab(route = "videos", label = "Videos", icon = R.drawable.ic_nav_videos),
)

// Classic nav chrome: #1C1C1C @ 0.85, 1dp white@0.09 border, dual soft shadows.
private val NavBarBackground = Color(0xD91C1C1C)
private val NavBarBorder = Color.White.copy(alpha = 0.09f)
private val ShadowOuter = Color(0x73000000) // black @ 0.45
private val ShadowInner = Color(0x4D000000) // black @ 0.30
private val PillShape = RoundedCornerShape(percent = 50)

@Composable
fun FloatingNavBar(
    selectedRoute: String?,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val slot = NavBarMath.slotForScreenWidth(maxWidth.value)
        val barWidth = NavBarMath.barWidthDp(slot)
        val barHeight = NavBarMath.barHeightDp(0f)

        Box(
            modifier = Modifier
                .width(barWidth.dp)
                .height(barHeight.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = PillShape,
                    ambientColor = ShadowOuter,
                    spotColor = ShadowOuter,
                )
                .shadow(
                    elevation = 3.dp,
                    shape = PillShape,
                    ambientColor = ShadowInner,
                    spotColor = ShadowInner,
                )
                .clip(PillShape)
                .background(NavBarBackground)
                .border(1.dp, NavBarBorder, PillShape)
                .padding(NavBarMath.PAD_DP.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row {
                LoupeTabs.forEach { tab ->
                    NavItem(
                        tab = tab,
                        selected = tab.route == selectedRoute,
                        onClick = { onTabSelected(tab.route) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItem(tab: LoupeTab, selected: Boolean, onClick: () -> Unit) {
    val contentColor = if (selected) Accent else TextSecondary
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .background(if (selected) Color(0xFF2E2E2E) else Color.Transparent)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = tab.label,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

