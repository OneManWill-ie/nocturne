package dev.nocturne.player

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup

@Composable
fun PlaylistChoices(
    playlists: List<TrackGroup>,
    onNew: () -> Unit,
    onPick: (TrackGroup) -> Unit,
) {
    LazyColumn(Modifier.heightIn(max = ChoicesHeight)) {
        item {
            TextButton(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("New playlist...") }
        }
        items(playlists, key = { it.key }) { playlist ->
            TextButton(onClick = { onPick(playlist) }, modifier = Modifier.fillMaxWidth()) { Text(playlist.name) }
        }
    }
}

private val ChoicesHeight = 360.dp
