package dev.nocturne.player

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Whether artists are named by their logo, and where logos come from. */
@Composable
fun LogoPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { LogoStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    val save = { next: LogoChoices ->
        choices = next
        store.save(next)
    }
    val note = Modifier.padding(SettingSide, 0.dp)
    SettingsColumn("Band logos", onBack) {
        SettingSwitch("Show logos in place of artists' names", choices.show) { save(choices.copy(show = it)) }
        SettingNote(
            "On an artist's page and in their hold menu. Put logo.png or clearlogo.png in the artist's " +
                "folder, or hold the artist and choose a logo image.",
            note,
        )
        if (choices.show) {
            HiddenPictures()
            SettingSwitch("Logos in the lists of artists", choices.inList) { save(choices.copy(inList = it)) }
            SettingNote("A logo stands in for the picture and name. Artists without one keep both.", note)
            SettingSwitch("Draw black logos in white", choices.lighten) { save(choices.copy(lighten = it)) }
            BackingChoice(choices.backing) { save(choices.copy(backing = it)) }
            LogoOnline(choices, save)
        }
    }
}

@Composable
private fun BackingChoice(
    selected: LogoBacking,
    onSelect: (LogoBacking) -> Unit,
) {
    SectionTitle("Behind the logo")
    SettingNote("On an artist page without the cover picture.", Modifier.padding(SettingSide, 0.dp))
    PageChoices(
        options = LogoBacking.entries,
        selected = selected,
        label = {
            when (it) {
                LogoBacking.Brightness -> "Light or dark"
                LogoBacking.Dark -> "Dark unless it would vanish"
                LogoBacking.Tinted -> "A shade of its colour"
                LogoBacking.Glow -> "A glow round dark logos"
                LogoBacking.None -> "Nothing"
            }
        },
        detail = {
            when (it) {
                LogoBacking.Brightness -> "By how bright the logo is on the whole"
                LogoBacking.Dark -> "Light only behind a logo that is nearly all black"
                LogoBacking.Tinted -> "Deep, or pale behind a nearly black logo"
                LogoBacking.Glow -> "The page stays as it is"
                LogoBacking.None -> null
            }
        },
        onSelect = onSelect,
    )
}

/** From Android 11, pictures among the music are kept from an app without "All files access". */
@Composable
private fun HiddenPictures() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    AllFilesRow("Not allowed, so Android hides logo.png files from Nocturne. Tap to allow it")
}

@Composable
private fun LogoOnline(
    choices: LogoChoices,
    save: (LogoChoices) -> Unit,
) {
    val context = LocalContext.current
    val note = Modifier.padding(SettingSide, 0.dp)
    SectionTitle("Looking online")
    SettingSwitch("Fetch missing logos", choices.fetch) { save(choices.copy(fetch = it)) }
    SettingNote(
        "Sends an artist's name and an album of theirs to musicbrainz.org to tell which band it is, then " +
            "asks Wikimedia. Many bands have no logo there.",
        note,
    )
    if (!choices.fetch) return
    SettingSwitch("Save fetched logos into the music folder", choices.save) { save(choices.copy(save = it)) }
    SettingNote("In the artist's folder, or in _logos when they have none.", note)
    if (choices.save) WriteAccess()
    OutlinedTextField(
        value = choices.audioDbKey,
        onValueChange = {
            save(choices.copy(audioDbKey = it))
            // Those not found before may be at the new source.
            LogoMisses(context).retry()
        },
        label = { Text("Your TheAudioDB key (optional)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 8.dp),
    )
    SettingNote(
        "Adds theaudiodb.com as a second place to look. Its free test key is meant for development, " +
            "so use a key of your own. Logos belong to their bands.",
        note,
    )
}

/** Shown only while files can't be written. */
@Composable
fun WriteAccess() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(FileAccess.canWrite(context)) }
    val screen =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            allowed = FileAccess.canWrite(context)
        }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    if (allowed) return
    TextButton(
        onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                screen.launch(FileAccess.settingsIntent(context))
            } else {
                ask.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        },
    ) { Text("Allow Nocturne to write files") }
}
