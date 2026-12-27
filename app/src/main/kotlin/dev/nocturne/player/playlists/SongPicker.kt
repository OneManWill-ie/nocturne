package dev.nocturne.player.playlists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.nocturne.library.browse.SearchIndex
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.art.Backdrop
import dev.nocturne.player.library.TrackLength
import dev.nocturne.player.nowplaying.displayArtist
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.FullScreenDialog
import dev.nocturne.player.ui.GrippedColumn
import dev.nocturne.player.ui.picked

/** The whole library with tick boxes; songs are added in the order ticked. */
@Composable
fun SongPicker(
    tracks: List<TrackEntity>,
    onPick: (List<TrackEntity>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<TrackEntity>() }
    val index = remember(tracks) { SearchIndex(tracks) }
    val shown = remember(index, query) { if (query.isBlank()) tracks else index.find(query).songs }
    Dialog(onDismissRequest = onDismiss, properties = FullScreenDialog) {
        Surface(Modifier.fillMaxSize(), contentColor = MaterialTheme.colorScheme.onBackground) {
            Backdrop()
            Column(Modifier.safeDrawingPadding()) {
                BackRow(onDismiss, "Add songs", "${picked.size} chosen") {
                    Button(
                        enabled = picked.isNotEmpty(),
                        onClick = {
                            onPick(picked.toList())
                            onDismiss()
                        },
                    ) { Text("Add") }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("Search") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Side),
                )
                GrippedColumn(Modifier.fillMaxSize()) {
                    items(shown, key = { it.id }) { track ->
                        val ticked = track in picked
                        PickRow(track, ticked) { if (ticked) picked.remove(track) else picked.add(track) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickRow(
    track: TrackEntity,
    ticked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(Side, RowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(displayArtist(track.artist), track.album).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TrackLength(track.durationMs, Modifier.padding(horizontal = RowPadding))
        Checkbox(checked = ticked, onCheckedChange = null)
    }
}

private val Side = 16.dp
private val RowPadding = 8.dp
