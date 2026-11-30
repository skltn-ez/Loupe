package com.sira.loupe.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

private val NavBarBackground = Color(0xEB1C1C1C) // #1C1C1C @ ~92%
private val NavItemSelectedBackground = Color(0xFF2E2E2E)
private val NavItemInactiveTint = Color(0xFFB8B8B8)
private val PillShape = RoundedCornerShape(50)

@Composable
fun FloatingNavBar(
    selectedRoute: String?,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            modifier = Modifier
                .shadow(elevation = 8.dp, shape = PillShape)
                .clip(PillShape)
                .background(NavBarBackground)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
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

@Composable
private fun NavItem(tab: LoupeTab, selected: Boolean, onClick: () -> Unit) {
    val contentColor = if (selected) Accent else NavItemInactiveTint
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .background(if (selected) NavItemSelectedBackground else Color.Transparent)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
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
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
