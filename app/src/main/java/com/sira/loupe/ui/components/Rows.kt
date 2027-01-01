package com.sira.loupe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType

private val CardShape = RoundedCornerShape(26.dp)

/** A rounded group of rows under a small label. */
@Composable
fun RowGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        text = title,
        style = LoupeType.group,
        color = LocalSkin.current.quiet,
        modifier = Modifier
            .padding(start = 30.dp, top = 20.dp, end = 30.dp, bottom = 8.dp)
            .semantics { heading() },
    )
    RowCard(content = content)
}

@Composable
fun RowCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(vertical = 6.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(CardShape)
            .background(LocalSkin.current.card)
            .padding(contentPadding),
        content = content,
    )
}

/** Icon tile, a title over a quieter line, and whatever goes at the end. */
@Composable
fun IconRow(
    icon: ImageVector,
    title: String,
    note: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    trailing: @Composable () -> Unit = {},
) = TileRow(
    title = title,
    note = note,
    modifier = modifier,
    contentPadding = contentPadding,
    tile = {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = LocalSkin.current.text,
            modifier = Modifier.size(20.dp),
        )
    },
    trailing = trailing,
)

/** As [IconRow], with anything in the tile. */
@Composable
fun TileRow(
    title: String,
    note: String,
    tile: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    trailing: @Composable () -> Unit = {},
) {
    val skin = LocalSkin.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(skin.tile),
            contentAlignment = Alignment.Center,
        ) { tile() }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = LoupeType.row,
                color = skin.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = note, style = LoupeType.rowNote, color = skin.quiet)
        }
        trailing()
    }
}
