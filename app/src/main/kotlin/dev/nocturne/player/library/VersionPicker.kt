package dev.nocturne.player.library

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import dev.nocturne.library.browse.AlbumVersion
import dev.nocturne.library.browse.count
import dev.nocturne.player.ui.Glyphs

/** A small arrow that drops down the other versions of the album. */
@Composable
fun VersionPicker(
    versions: List<AlbumVersion>,
    albumKey: String,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    if (versions.none { it.album.key == albumKey }) return
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Glyphs.Down, contentDescription = "Other versions")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (version in versions) {
                val here = version.album.key == albumKey
                DropdownMenuItem(
                    text = { Text("${version.label} · ${count(version.album.tracks.size, "song")}") },
                    trailingIcon = { Icon(Glyphs.Check, null, tint = if (here) tick() else Color.Transparent) },
                    onClick = {
                        open = false
                        if (!here) onPick(version.album.key)
                    },
                )
            }
        }
    }
}

@Composable
private fun tick(): Color = MaterialTheme.colorScheme.primary
