package dev.nocturne.player

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity

/** Pick a playlist file for [tracks], or name a new one. */
@Composable
fun AddToPlaylistDialog(
    tracks: List<TrackEntity>,
    playlists: List<TrackGroup>?,
    shelf: PlaylistShelf,
    onDismiss: () -> Unit,
) {
    var naming by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shelf.reload() }
    if (naming) {
        NewPlaylistDialog(onCreate = { shelf.create(it, tracks) }, onDismiss = onDismiss)
    } else if (playlists != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Add to playlist") },
            text = {
                PlaylistChoices(
                    playlists,
                    onNew = { naming = true },
                    onPick = {
                        shelf.add(it, tracks)
                        onDismiss()
                    },
                )
            },
            confirmButton = {},
        )
    }
}

@Composable
fun NewPlaylistDialog(
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New playlist") },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Name") })
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onCreate(name)
                    onDismiss()
                },
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
