package dev.nocturne.player.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.AlbumVersion
import dev.nocturne.library.browse.count
import dev.nocturne.player.ui.Glyphs

/** "Versions" and an arrow that drop down the other versions of the album. */
@Composable
fun VersionPicker(
    versions: List<AlbumVersion>,
    albumKey: String,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    if (versions.none { it.album.key == albumKey }) return
    // The arrow turns over to point back up while the list is open.
    val turn by animateFloatAsState(if (open) HALF_TURN else 0f, tween(TURN_MS), label = "versions arrow")
    Box {
        TextButton(
            onClick = { open = true },
            colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
        ) {
            Text("Versions", style = MaterialTheme.typography.titleSmall)
            Icon(Glyphs.Down, contentDescription = null, modifier = Modifier.padding(start = 6.dp).rotate(turn))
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

private const val HALF_TURN = 180f
private const val TURN_MS = 250

@Composable
private fun tick(): Color = MaterialTheme.colorScheme.primary
