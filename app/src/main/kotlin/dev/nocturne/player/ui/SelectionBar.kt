package dev.nocturne.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.Menus

/** Stands where the mini-player does while songs are being picked. */
@Composable
fun SelectionBar(
    selection: Selection,
    actions: LibraryActions,
    menus: Menus,
) {
    // Each action takes the songs and finishes the picking.
    fun with(act: (List<TrackEntity>) -> Unit) {
        val tracks = selection.tracks
        selection.clear()
        act(tracks)
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Gap), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = selection::clear) { Icon(Glyphs.Close, contentDescription = "Stop selecting") }
                Text(
                    "${selection.chosen.size} selected",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = selection::selectAll) { Text("Select all") }
            }
            Row(Modifier.fillMaxWidth()) {
                BarButton(Glyphs.Play, "Play", Modifier.weight(1f)) { with { actions.play(it) } }
                BarButton(Glyphs.Next, "Play next", Modifier.weight(1f)) { with(actions::playNext) }
                BarButton(Glyphs.Plus, "Queue", Modifier.weight(1f)) { with(actions::addToQueue) }
                BarButton(Glyphs.Note, "Playlist", Modifier.weight(1f)) { with { menus.adding = it } }
                MoreButton(selection, actions, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MoreButton(
    selection: Selection,
    actions: LibraryActions,
    modifier: Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        BarButton(Glyphs.More, "More", Modifier.fillMaxWidth()) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (favorite in listOf(true, false)) {
                DropdownMenuItem(
                    text = { Text(if (favorite) "Add to favorites" else "Remove from favorites") },
                    onClick = {
                        open = false
                        actions.track.setFavorite(selection.tracks, favorite)
                        selection.clear()
                    },
                )
            }
            selection.remove?.let { remove ->
                DropdownMenuItem(
                    text = { Text("Remove from playlist") },
                    onClick = {
                        open = false
                        val keys = selection.chosen
                        selection.clear()
                        remove(keys)
                    },
                )
            }
        }
    }
}

@Composable
private fun BarButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = Gap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null)
        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
    }
}

private val Gap = 8.dp
