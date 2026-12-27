package dev.nocturne.player.library

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.playback.history.PlayHistoryChoices
import dev.nocturne.playback.history.PlayHistoryStore
import dev.nocturne.player.settings.PageChoices
import dev.nocturne.player.settings.SettingNote
import dev.nocturne.player.settings.SettingSide
import dev.nocturne.player.settings.SettingSwitch
import dev.nocturne.player.settings.SettingsColumn
import dev.nocturne.player.ui.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** What counts as a play, and the lists made from them. */
@Composable
fun HistoryPage(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { PlayHistoryStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    val save = { next: PlayHistoryChoices ->
        choices = next
        store.save(next)
    }
    SettingsColumn("Play history", onBack) {
        SettingNote("The lists are on the Playlists tab once something has been played.", Note)
        SectionTitle("Lists")
        SettingSwitch("Recently played", choices.lists.recent) {
            save(choices.copy(lists = choices.lists.copy(recent = it)))
        }
        SettingSwitch("Most played", choices.lists.most) {
            save(choices.copy(lists = choices.lists.copy(most = it)))
        }
        SectionTitle("Songs in each")
        PageChoices(LENGTHS, choices.lists.length, { "$it" }) {
            save(choices.copy(lists = choices.lists.copy(length = it)))
        }
        SectionTitle("Counts as played after")
        PageChoices(SHARES, choices.percent, ::shareLabel) { save(choices.copy(percent = it)) }
        SettingNote("Four minutes of a long song always counts.", Note)
        ClearHistory()
    }
}

@Composable
private fun ClearHistory() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    TextButton(onClick = { asking = true }, modifier = Note) { Text("Clear play history") }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Clear play history?") },
        text = { Text("Play counts and times are forgotten for good. Your songs and playlists stay.") },
        confirmButton = {
            TextButton(onClick = {
                scope.launch(Dispatchers.IO) { LibraryDatabase.getInstance(context).plays().clear() }
                asking = false
            }) { Text("Clear") }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text("Cancel") } },
    )
}

private fun shareLabel(percent: Int): String =
    when (percent) {
        SHARES.first() -> "A quarter of the song"
        SHARES.last() -> "Nearly all of it"
        else -> "Half of the song"
    }

@Suppress("MagicNumber") // the choices offered
private val LENGTHS = listOf(25, 50, 100, 250)

@Suppress("MagicNumber")
private val SHARES = listOf(25, 50, 90)

private val Note = Modifier.padding(horizontal = SettingSide, vertical = 4.dp)
