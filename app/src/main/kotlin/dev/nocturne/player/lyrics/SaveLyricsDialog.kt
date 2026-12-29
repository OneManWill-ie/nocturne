@file:Suppress("MatchingDeclarationName") // what is asked before lyrics are saved

package dev.nocturne.player.lyrics

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.Uncensored
import dev.nocturne.player.library.Menus
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.launch

/**
 * Saves [Menus.savingLyrics], asking first where to, if that is wanted, and
 * whether to go ahead, if anything would be written over or changed.
 */
@Composable
fun SaveLyricsDialog(menus: Menus) {
    val track = menus.savingLyrics ?: return
    key(track.path) { Saving(track) { menus.savingLyrics = null } }
}

private class Asked(val pending: PendingLyrics, val replaced: List<String>)

@Composable
private fun Saving(
    track: TrackEntity,
    onDone: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val saveAs = rememberLyricSettings().saveAs
    var asked by remember { mutableStateOf<Asked?>(null) }
    var picked by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        val pending = LyricSaver.pending(context, track)
        if (pending == null) onDone() else asked = Asked(pending, LyricSaver.replaced(track, pending))
    }
    asked?.let { ready -> Ask(track, ready, saveAs, picked, { picked = it }, onDone) }
}

/** Whatever still has to be asked before [ready] can be written, then the writing. */
@Suppress("LongParameterList")
@Composable
private fun Ask(
    track: TrackEntity,
    ready: Asked,
    saveAs: LyricSaveAs,
    picked: Boolean?,
    onPick: (toTags: Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    // Retimed ones go back where they were.
    val retimed = ready.pending.kind == DraftKind.Retimed
    val toTags = picked ?: (saveAs == LyricSaveAs.Tags).takeIf { retimed || saveAs != LyricSaveAs.Ask }
    val changes = ready.pending.uncensored?.restored.orEmpty()
    when {
        toTags == null -> WhereDialog(onPick, onDone)
        changes.isEmpty() && ready.replaced.isEmpty() ->
            LaunchedEffect(Unit) {
                save(context, track, ready.pending, toTags)
                onDone()
            }
        else ->
            ConfirmDialog(ready, onDone) { restore ->
                save(context, track, if (restore) ready.pending else ready.pending.asWritten(), toTags)
                onDone()
            }
    }
}

@Composable
private fun WhereDialog(
    onPick: (toTags: Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Save lyrics") },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = { onPick(false) }) { Text("As a file beside the song") }
                TextButton(onClick = { onPick(true) }) { Text("In the song's tags") }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun ConfirmDialog(
    asked: Asked,
    onCancel: () -> Unit,
    onSave: (restore: Boolean) -> Unit,
) {
    val words = asked.pending.uncensored
    val changes = words?.restored.orEmpty()
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Save lyrics") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (changes.isNotEmpty() && words != null) Changes(words)
                if (asked.replaced.isNotEmpty()) {
                    val verb = if (asked.pending.kind == DraftKind.Retimed) "Writes over" else "Takes the place of"
                    Text("$verb ${asked.replaced.joinToString()}.")
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(true) }) { Text("Save") } },
        dismissButton = {
            Row {
                TextButton(onClick = onCancel) { Text("Cancel") }
                if (changes.isNotEmpty()) TextButton(onClick = { onSave(false) }) { Text("Save as written") }
            }
        },
    )
}

@Composable
private fun Changes(words: Uncensored) {
    Text("These words will be put back:")
    for (change in words.restored) {
        val times = if (change.times > 1) "  (${change.times} times)" else ""
        Text("${change.written} → ${change.word}$times")
    }
    if (words.unknown.isNotEmpty()) Text("Left as they are: ${words.unknown.joinToString()}")
}

private fun save(
    context: Context,
    track: TrackEntity,
    pending: PendingLyrics,
    toTags: Boolean,
) {
    // Outlives the menu it was chosen from.
    RatingSaver.scope.launch { LyricSaver.save(context, track, pending, toTags) }
}
