package com.sira.loupe.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun ViewerScreen(
    albumId: Long,
    startIndex: Int,
    modifier: Modifier = Modifier,
) {
    // Placeholder until phase 2 (pager + zoom).
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Viewer — item $startIndex",
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
