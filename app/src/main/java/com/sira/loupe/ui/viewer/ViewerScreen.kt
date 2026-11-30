package com.sira.loupe.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun ViewerScreen(
    source: String,
    startIndex: Int,
    modifier: Modifier = Modifier,
) {
    // Placeholder until phase 2 (pager over the source + zoom).
    val viewerSource = ViewerSource.decode(source)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Viewer — ${viewerSource.label}, item $startIndex",
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
