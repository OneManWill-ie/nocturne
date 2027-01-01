package dev.nocturne.player.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.player.files.LibraryKeeper
import dev.nocturne.player.playlists.PlaylistPlaces
import dev.nocturne.player.settings.places.folderName
import dev.nocturne.player.ui.SectionTitle

/** Where new playlists are saved, and where playlists are read from. */
@Composable
fun PlaylistFoldersPage(
    onChanged: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val places = remember { PlaylistPlaces(context) }
    var saveIn by remember { mutableStateOf(places.saveIn) }
    var readOnly by remember { mutableStateOf(places.readOnly) }
    val saveAt = { folder: String? ->
        places.saveIn = folder
        saveIn = folder
        onChanged()
    }
    val readFrom = { folders: Set<String> ->
        places.readOnly = folders
        readOnly = folders
        onChanged()
    }
    val pickSave = folderPicker { saveAt(it) }
    val pickRead = folderPicker { readFrom(readOnly + it) }
    val note = Modifier.padding(SettingSide, 4.dp)
    SettingsColumn("Playlist folders", onBack) {
        SectionTitle("New playlists are saved in")
        val automatic = "Automatic: where your playlists are"
        Setting("Folder", saveIn?.let(::folderName) ?: automatic) { pickSave() }
        if (saveIn != null) Setting("Go back to automatic", automatic) { saveAt(null) }
        SectionTitle("Playlists are read from")
        val where =
            if (readOnly.isEmpty()) {
                "Anywhere in the music folder. Add folders to read only those."
            } else {
                "Only the folders below, and the one new playlists are saved in."
            }
        SettingNote(where, note)
        for (folder in readOnly.sorted()) {
            Setting(folderName(folder), "Tap to remove") { readFrom(readOnly - folder) }
        }
        Setting("Add a folder", "Choose a folder to read playlists from") { pickRead() }
    }
}

/** Asks for a folder with the system's picker. */
@Composable
private fun folderPicker(onPicked: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
            tree?.let { LibraryKeeper.folderPicked(context, it) }?.let(onPicked)
        }
    return { launcher.launch(null) }
}
