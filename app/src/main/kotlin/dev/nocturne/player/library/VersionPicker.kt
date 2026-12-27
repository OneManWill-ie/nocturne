package dev.nocturne.player.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.AlbumVersion
import dev.nocturne.library.browse.count
import dev.nocturne.player.ui.Glyphs

/** Which version of the album this is, and the others to change to. */
@Composable
fun VersionPicker(
    versions: List<AlbumVersion>,
    albumKey: String,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val shown = versions.firstOrNull { it.album.key == albumKey } ?: return
    Box(Modifier.padding(top = 8.dp)) {
        OutlinedButton(onClick = { open = true }) {
            Text(shown.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
