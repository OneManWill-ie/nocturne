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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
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
    ReadPlaylists(shelf)
    if (naming) {
        NameDialog("New playlist", "Create", "", onDismiss) { shelf.create(it, tracks) }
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

/** Reads the playlist files as whatever shows them opens. */
@Composable
fun ReadPlaylists(shelf: PlaylistShelf) {
    LaunchedEffect(Unit) { shelf.reload() }
}

/** Asks for a playlist's name. */
@Composable
fun NameDialog(
    title: String,
    confirm: String,
    initial: String,
    onDismiss: () -> Unit,
    onName: (String) -> Unit,
) {
    // An old name starts selected, so typing replaces it.
    var name by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name") },
                modifier = Modifier.focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = {
            TextButton(
                enabled = name.text.isNotBlank(),
                onClick = {
                    onName(name.text)
                    onDismiss()
                },
            ) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
