package dev.nocturne.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Everything that is set once and left. */
@Composable
fun SettingsPage(
    state: LibraryState,
    actions: LibraryActions,
) {
    var replayGainOpen by rememberSaveable { mutableStateOf(false) }
    if (replayGainOpen) ReplayGainDialog(onDismiss = { replayGainOpen = false })
    var lyricsOpen by rememberSaveable { mutableStateOf(false) }
    if (lyricsOpen) LyricsDialog(onDismiss = { lyricsOpen = false })
    val idle = !state.isScanning
    Column(Modifier.fillMaxSize()) {
        BackRow(actions.navigator::back, "Settings")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionTitle("Library")
            Setting("Music folder", folderName(state.musicRoot), idle, actions.chooseFolder)
            val scanning = if (idle) "Look for new and changed files" else "Scanning..."
            Setting("Rescan library", scanning, idle, actions.rescan)
            SectionTitle("Layout")
            Setting("Library tabs", "Which show, and in what order") {
                actions.navigator.open(DetailKind.Tabs, "")
            }
            SectionTitle("Playback")
            Setting("ReplayGain", "Loudness levelling and preamp") { replayGainOpen = true }
            Setting("Lyrics", "Which to show, and their timing") { lyricsOpen = true }
        }
    }
}

/** The path without the part every phone shares. */
private fun folderName(path: String): String = path.removePrefix("/storage/emulated/0").trim('/').ifEmpty { "All" }

@Composable
private fun Setting(
    title: String,
    detail: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(Side, Gap),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val Side = 16.dp
private val Gap = 10.dp
