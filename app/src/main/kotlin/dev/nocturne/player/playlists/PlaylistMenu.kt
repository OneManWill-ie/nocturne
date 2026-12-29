package dev.nocturne.player.playlists

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.online.playlistPicture
import dev.nocturne.library.playlist.PathStyle
import dev.nocturne.player.DetailKind
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.ui.Glyphs
import java.io.File

private enum class Asking { Nothing, Menu, Name, Delete }

/** What can be done with the playlist file whose page is open. */
@Composable
fun PlaylistMenu(
    playlist: TrackGroup,
    actions: LibraryActions,
    onRepath: (PathStyle) -> Unit,
    onViewFile: () -> Unit,
) {
    var asking by remember { mutableStateOf(Asking.Nothing) }
    val done = { asking = Asking.Nothing }
    Box {
        IconButton(onClick = { asking = Asking.Menu }) {
            Icon(Glyphs.More, contentDescription = "Playlist options")
        }
        DropdownMenu(expanded = asking == Asking.Menu, onDismissRequest = done) {
            val convert: (PathStyle) -> Unit = { style ->
                done()
                onRepath(style)
            }
            val view = {
                done()
                onViewFile()
            }
            DropdownMenuItem(text = { Text("View file") }, onClick = view)
            DropdownMenuItem(text = { Text("Make paths relative") }, onClick = { convert(PathStyle.Relative) })
            DropdownMenuItem(text = { Text("Make paths absolute") }, onClick = { convert(PathStyle.Absolute) })
            DropdownMenuItem(text = { Text("Rename") }, onClick = { asking = Asking.Name })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { asking = Asking.Delete })
        }
    }
    val navigator = actions.navigator
    if (asking == Asking.Name) {
        NameDialog("Rename playlist", "Rename", playlist.name, done) { name ->
            actions.playlists.rename(playlist, name) { key ->
                navigator.back()
                navigator.open(DetailKind.Playlist, key)
            }
        }
    }
    if (asking == Asking.Delete) {
        DeleteDialog(playlist, done) { actions.playlists.delete(playlist, navigator::back) }
    }
}

@Composable
private fun DeleteDialog(
    playlist: TrackGroup,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    val file = playlist.key.substringAfterLast('/')
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${playlist.name}?") },
        text = {
            val picture = playlistPicture(File(playlist.key))?.let { " Its picture goes with it." }.orEmpty()
            Text("$file is removed from your phone for good. The songs in it stay.$picture")
        },
        confirmButton = {
            TextButton(onClick = {
                onDelete()
                onDismiss()
            }) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Names a new playlist file holding the whole queue. */
@Composable
fun SaveQueueDialog(
    tracks: List<TrackEntity>,
    shelf: PlaylistShelf,
    onDismiss: () -> Unit,
) {
    // The others are read first: the new one goes beside them.
    ReadPlaylists(shelf)
    if (shelf.playlists != null) {
        NameDialog("Save queue as playlist", "Save", "", onDismiss) { shelf.create(it, tracks) }
    }
}
