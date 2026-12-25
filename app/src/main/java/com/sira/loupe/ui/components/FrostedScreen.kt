package com.sira.loupe.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import com.sira.loupe.ui.theme.GridBackground

private val HeaderHeight = 64.dp

/** Space a scrolling screen leaves at its top, so it starts below the floating header. */
@Composable
fun headerClearance(): Dp =
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + HeaderHeight

/**
 * A screen over a blurred photo. Pills in [overlay] frost whatever [content] shows
 * behind them; pills inside [content] sit on the blurred photo already.
 */
@Composable
fun FrostedScreen(
    backdropUri: String?,
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val frost = remember { FrostState() }
    Box(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalFrost provides null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .frostSource(frost)
                    .background(GridBackground),
            ) {
                PhotoBackdrop(backdropUri)
                content()
            }
        }
        CompositionLocalProvider(LocalFrost provides frost) { overlay() }
    }
}

/** The photo as a dim wash of its colors. */
@Composable
private fun PhotoBackdrop(uri: String?) {
    val context = LocalContext.current
    Crossfade(targetState = uri, animationSpec = tween(300), label = "backdrop") { shown ->
        if (shown != null) {
            val request = remember(context, shown) {
                ImageRequest.Builder(context)
                    .data(shown)
                    .size(96)
                    .allowHardware(false)
                    .transformations(BackdropBlur())
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GridBackground.copy(alpha = 0.7f)),
        )
    }
}

/** Floating top row: optional back or close button, title, count, optional settings button. */
@Composable
fun BoxScope.ScreenHeader(
    title: String,
    count: String? = null,
    countIcon: ImageVector? = null,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
) {
    // Keeps the status bar readable over bright photos.
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(headerClearance() + 24.dp)
            .background(
                Brush.verticalGradient(
                    listOf(GridBackground.copy(alpha = 0.7f), GridBackground.copy(alpha = 0f)),
                ),
            ),
    )
    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) PillBackButton(onClick = onBack)
        if (onClose != null) {
            PillIconButton(
                icon = Icons.Filled.Close,
                contentDescription = "Cancel selection",
                onClick = onClose,
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            if (title.isNotEmpty()) PillTitle(title)
        }
        if (count != null && countIcon != null) PillCount(text = count, icon = countIcon)
        if (onOpenSettings != null) {
            PillIconButton(
                icon = Icons.Outlined.Settings,
                contentDescription = "Settings",
                onClick = onOpenSettings,
            )
        }
    }
}
