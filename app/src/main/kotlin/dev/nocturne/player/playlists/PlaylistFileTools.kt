package dev.nocturne.player.playlists

import android.os.Environment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.count
import dev.nocturne.library.playlist.PathStyle
import dev.nocturne.library.playlist.PlaylistChange
import dev.nocturne.library.playlist.PlaylistFiles
import dev.nocturne.library.playlist.PlaylistPaths
import dev.nocturne.library.playlist.Repathed
import dev.nocturne.player.ui.BackRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.Paths

/** The playlist file as it is on the phone, over the whole screen. */
@Composable
fun PlaylistFileText(
    playlist: TrackGroup,
    onDismiss: () -> Unit,
) {
    var lines by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(playlist.key) { lines = withContext(Dispatchers.IO) { fileLines(playlist.key) } }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column {
                BackRow(onDismiss, playlist.key.substringAfterLast('/'), count(lines.size, "line")) {}
                SelectionContainer {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
                        items(lines) { line ->
                            Text(line, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

private fun fileLines(key: String): List<String> =
    try {
        PlaylistFiles.text(Paths.get(key)).trimEnd().lines()
    } catch (ignored: IOException) {
        listOf("Couldn't read the file.")
    }

/** A message at the foot of the page, with Undo when there is something to take back. */
suspend fun SnackbarHostState.offer(
    message: String,
    undo: (() -> Unit)?,
) {
    currentSnackbarData?.dismiss()
    val answer = showSnackbar(message, actionLabel = undo?.let { "Undo" }, withDismissAction = undo != null)
    if (answer == SnackbarResult.ActionPerformed) undo?.invoke()
}

/** Writes every path line of [playlist] in [style], then says how it went. */
fun CoroutineScope.convertPaths(
    shelf: PlaylistShelf,
    playlist: TrackGroup,
    style: PathStyle,
    snackbar: SnackbarHostState,
) {
    val folder = Paths.get(playlist.key).parent ?: return
    val storage = Environment.getExternalStorageDirectory().toPath()
    val lines = playlist.lines.orEmpty().map { it.path }
    // Saving calls back after this coroutine has ended, so the message goes in the page's own scope.
    val page = this
    launch {
        val paths = PlaylistPaths(folder, shelf.musicRoot(), storage)
        val done = withContext(Dispatchers.IO) { paths.repathed(lines, style) }
        val message = repathMessage(done, style)
        if (done.changed == 0) {
            snackbar.offer(message, null)
        } else {
            shelf.change(playlist, PlaylistChange.Repath(done.renamed)) { edit ->
                page.launch { snackbar.offer(message) { shelf.undo(edit) } }
            }
        }
    }
}

/** What a conversion did, in a sentence or two. */
private fun repathMessage(
    done: Repathed,
    style: PathStyle,
): String {
    val kind = style.name.lowercase()
    val left = "${done.unplaced} couldn't be converted and stayed as written."
    return when {
        done.changed == 0 && done.unplaced == 0 -> "The paths are already $kind."
        done.changed == 0 -> "Nothing changed: $left"
        done.unplaced == 0 -> "Made ${count(done.changed, "path")} $kind."
        else -> "Made ${count(done.changed, "path")} $kind. $left"
    }
}
