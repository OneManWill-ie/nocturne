package dev.nocturne.player.lyrics

import android.content.Context
import android.media.MediaScannerConnection
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.LyricSync
import dev.nocturne.library.lyrics.Lyrics
import dev.nocturne.library.lyrics.lyricPlaces
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Paths

/** How far holding a timing button moves lyrics. */
private const val LEAP_MS = 1_000

/**
 * What can be done with the lyrics on screen, under them: nothing for a song's
 * own, until they are searched for or their timing is to be changed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LyricTools(
    track: TrackEntity,
    lyrics: Lyrics,
    stepMs: Int,
) {
    val context = LocalContext.current.applicationContext
    val path = track.path
    val draft = LyricDrafts.of(path)
    FoundDraft(track)
    if (LyricDrafts.searching == path) Text("Looking…", color = Color.White)
    if (draft == null) {
        RemoveFound(path)
        return
    }
    var deleting by remember(path) { mutableStateOf(false) }
    if (lyrics.sync != LyricSync.None) {
        TimingRow(draft.offsetMs, stepMs) { by ->
            LyricDrafts.change(context, path) { it.moved(by ?: -it.offsetMs) }
        }
    }
    FlowRow(Modifier.fillMaxWidth(), Arrangement.Center) {
        if (draft.candidates.size > 1) {
            TextButton(onClick = { LyricDrafts.change(context, path) { it.next() } }) {
                Text("Next (${draft.index + 1}/${draft.candidates.size})")
            }
        }
        when (draft.kind) {
            DraftKind.Found -> RemoveFound(path)
            DraftKind.Replacement -> {
                TextButton(onClick = { LyricDrafts.drop(path) }) { Text("Revert") }
                TextButton(onClick = { deleting = true }) { Text("Delete all") }
            }
            DraftKind.Retimed -> TextButton(onClick = { LyricDrafts.drop(path) }) { Text("Cancel") }
        }
    }
    if (deleting) DeleteAllDialog(track) { deleting = false }
}

/** Gives looked-up lyrics left unsaved from before their draft back, or takes away a stale one. */
@Composable
private fun FoundDraft(track: TrackEntity) {
    val context = LocalContext.current.applicationContext
    val path = track.path
    val kind = LyricDrafts.of(path)?.kind
    LaunchedEffect(path, LyricShelf.version, kind) {
        if (kind != null && kind != DraftKind.Found) return@LaunchedEffect
        val pending = LyricSaver.pending(context, track)?.takeIf { it.kind == DraftKind.Found }
        if (pending == null) {
            LyricDrafts.drop(path)
        } else if (kind == null) {
            LyricDrafts.put(path, LyricDraft(DraftKind.Found, listOf(pending.text)))
        }
    }
}

/** [onMove] gets the change asked for, or null to go back to the times as they were. */
@Composable
private fun TimingRow(
    offsetMs: Int,
    stepMs: Int,
    onMove: (Int?) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Nudge("‹ Sooner", { onMove(-stepMs) }, { onMove(-LEAP_MS) })
        Text(
            timingLabel(offsetMs),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.clickable { onMove(null) }.padding(Side),
        )
        Nudge("Later ›", { onMove(stepMs) }, { onMove(LEAP_MS) })
    }
}

@OptIn(ExperimentalFoundationApi::class) // long press
@Composable
private fun Nudge(
    label: String,
    onTap: () -> Unit,
    onHold: () -> Unit,
) {
    Text(
        label,
        style = MaterialTheme.typography.titleSmall,
        color = Color.White,
        modifier = Modifier.combinedClickable(onClick = onTap, onLongClick = onHold).padding(Side),
    )
}

@Composable
private fun DeleteAllDialog(
    track: TrackEntity,
    onDone: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    var places by remember(track.path) { mutableStateOf<String?>(null) }
    LaunchedEffect(track.path) {
        places = withContext(Dispatchers.IO) { lyricPlaces(Paths.get(track.path)).joinToString(transform = ::describe) }
    }
    val listed = places ?: return
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Delete all lyrics?") },
        text = { Text("This removes $listed from the song. It can't be undone.") },
        confirmButton = {
            TextButton(
                onClick = {
                    onDone()
                    // Outlives the screen it was asked from.
                    RatingSaver.scope.launch { deleteAll(context, track) }
                },
            ) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}

private suspend fun deleteAll(
    context: Context,
    track: TrackEntity,
) {
    val stayed = LyricShelf.removeAll(context, track.path)
    // The tags may have been rewritten, as after a rating.
    LibraryDatabase.getInstance(context).dao().setSize(track.id, File(track.path).length())
    MediaScannerConnection.scanFile(context, arrayOf(track.path), null, null)
    val message =
        if (stayed.isEmpty()) "Lyrics deleted" else "Couldn't remove ${stayed.joinToString(transform = ::describe)}"
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

private val Side = 12.dp
