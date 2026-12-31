package dev.nocturne.player.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.AlbumVersion
import dev.nocturne.library.browse.count
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.menu.PopItem
import dev.nocturne.player.ui.menu.PopMenu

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
        val items =
            versions.map { version ->
                val here = version.album.key == albumKey
                PopItem("${version.label} · ${count(version.album.tracks.size, "song")}", ticked = here) {
                    if (!here) onPick(version.album.key)
                }
            }
        PopMenu(open, { open = false }, listOf(items))
    }
}

private const val HALF_TURN = 180f
private const val TURN_MS = 250
