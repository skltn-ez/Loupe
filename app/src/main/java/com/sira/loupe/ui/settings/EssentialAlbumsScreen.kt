package com.sira.loupe.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sira.loupe.R
import com.sira.loupe.data.Album
import com.sira.loupe.data.EssentialAlbums
import com.sira.loupe.settings.LoupeSettings
import com.sira.loupe.ui.Labels
import com.sira.loupe.ui.components.RowCard
import com.sira.loupe.ui.components.Thumbnail
import com.sira.loupe.ui.components.TileRow
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType

/** Switches for which of [albums] show in Pictures and Videos. Null while they load. */
@Composable
fun EssentialAlbumsScreen(
    albums: List<Album>?,
    onChange: ((LoupeSettings) -> LoupeSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hidden = LocalSettings.current.hiddenAlbums
    SettingsPage(title = "Essential albums", onBack = onBack, modifier = modifier) {
        Text(
            text = "Albums you switch off don't show in Pictures and Videos. " +
                "They stay in Albums, and nothing is moved or deleted.",
            style = LoupeType.rowNote,
            color = LocalSkin.current.quiet,
            modifier = Modifier.padding(start = 30.dp, top = 20.dp, end = 30.dp, bottom = 14.dp),
        )
        if (albums.isNullOrEmpty()) return@SettingsPage
        RowCard {
            val hiddenCount = albums.count { it.id in hidden }
            SwitchRow(
                icon = loupeIcon(R.drawable.ic_albums),
                title = "All albums",
                note = if (hiddenCount == 0) "All switched on" else "${Labels.count(hiddenCount)} switched off",
                checked = hiddenCount == 0,
            ) { on ->
                onChange { it.copy(hiddenAlbums = EssentialAlbums.setAll(it.hiddenAlbums, albums, on)) }
            }
        }
        RowCard(Modifier.padding(top = 12.dp)) {
            albums.forEach { album ->
                key(album.id) {
                    AlbumRow(album, essential = album.id !in hidden) { on ->
                        onChange {
                            it.copy(hiddenAlbums = EssentialAlbums.set(it.hiddenAlbums, album.id, on))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumRow(album: Album, essential: Boolean, onChange: (Boolean) -> Unit) {
    TileRow(
        title = album.name,
        note = Labels.items(album.count),
        modifier = Modifier.toggleable(
            value = essential,
            role = Role.Switch,
            onValueChange = onChange,
        ),
        tile = {
            album.cover?.let { Thumbnail(uri = it.contentUri, contentDescription = null) }
        },
        trailing = { LoupeSwitch(essential) },
    )
}
