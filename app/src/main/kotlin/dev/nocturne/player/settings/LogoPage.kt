package dev.nocturne.player.settings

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
import dev.nocturne.library.online.MORE_LOGOS
import dev.nocturne.library.online.PictureSource
import dev.nocturne.player.files.FileAccess
import dev.nocturne.player.logos.LogoBacking
import dev.nocturne.player.logos.LogoChoices
import dev.nocturne.player.logos.LogoMisses
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.ui.SectionTitle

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
    SettingsColumn("Artist and playlist pictures", onBack) {
        PictureSettings()
        SettingSwitch("Draw black logos and icons in white", choices.lighten) { save(choices.copy(lighten = it)) }
        SectionTitle("Band logos")
        HiddenPictures()
        SettingSwitch("Show logos in place of artists' names", choices.show) { save(choices.copy(show = it)) }
        SettingNote(
            "On an artist's page and in their hold menu. Put logo.png or clearlogo.png in the artist's " +
                "folder, or hold the artist and choose a logo.",
            note,
        )
        if (choices.show) {
            SeveralLogos(choices, save)
            SettingSwitch("Logos in the lists of artists", choices.inList) { save(choices.copy(inList = it)) }
            SettingNote(
                "A logo stands in for the name, and for the cover picture unless they have an icon.",
                note,
            )
            BackingChoice(choices.backing) { save(choices.copy(backing = it)) }
            SettingSwitch("Narrow logos up beside the back arrow", choices.raise) { save(choices.copy(raise = it)) }
            SettingNote("On the same page, for a logo that wouldn't run into the arrow there.", note)
            LogoOnline(choices, save)
        }
        SearchSites(choices, save)
    }
}

@Composable
private fun BackingChoice(
    selected: LogoBacking,
    onSelect: (LogoBacking) -> Unit,
) {
    SectionTitle("Behind the logo")
    SettingNote(
        "On an artist page without the cover picture. Hold an artist to choose for them alone.",
        Modifier.padding(SettingSide, 0.dp),
    )
    PageChoices(
        options = LogoBacking.entries,
        selected = selected,
        label = { it.label },
        detail = { it.detail },
        onSelect = onSelect,
    )
}

/** From Android 11, pictures among the music are kept from an app without "All files access". */
@Composable
private fun HiddenPictures() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    AllFilesRow("Not allowed, so Android hides picture files from Nocturne. Tap to allow it")
}

@Composable
private fun SeveralLogos(
    choices: LogoChoices,
    save: (LogoChoices) -> Unit,
) {
    val note = Modifier.padding(SettingSide, 0.dp)
    SettingSwitch("More than one logo for a band", choices.several) { save(choices.copy(several = it)) }
    SettingNote("Choosing adds another. Step through them with Next logo, under the three dots.", note)
    if (!choices.several) return
    OutlinedTextField(
        value = choices.more,
        onValueChange = { save(choices.copy(more = it)) },
        label = { Text("Names for the others") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 4.dp),
    )
    SettingNote("{n} counts from 2: $MORE_LOGOS finds logo2.png, logo3.png beside logo.png.", note)
    SettingSwitch("Swipe between logos", choices.swipe) { save(choices.copy(swipe = it)) }
    SettingNote("Swipe the logo left or right on an artist's page. The one left showing stays.", note)
    SettingSwitch("A different logo each time", choices.random) { save(choices.copy(random = it)) }
    SettingNote("Another one is picked each time you leave the artist's page.", note)
}

@Composable
private fun LogoOnline(
    choices: LogoChoices,
    save: (LogoChoices) -> Unit,
) {
    val note = Modifier.padding(SettingSide, 0.dp)
    SectionTitle("Looking online")
    SettingSwitch("Fetch missing logos", choices.fetch) { save(choices.copy(fetch = it)) }
    SettingNote(
        "Sends an artist's name and an album of theirs to musicbrainz.org to tell which band it is, then " +
            "asks fanart.tv (with your key), Wikimedia and TheAudioDB (with your key).",
        note,
    )
    if (!choices.fetch) return
    SettingSwitch("Save fetched logos into the music folder", choices.save) { save(choices.copy(save = it)) }
    SettingNote("In the artist's folder, or in _logos when they have none.", note)
    if (choices.save) WriteAccess()
}

/** The sites Find online asks, for logos and icons alike, and the user's keys for them. */
@Composable
private fun SearchSites(
    choices: LogoChoices,
    save: (LogoChoices) -> Unit,
) {
    val context = LocalContext.current
    val note = Modifier.padding(SettingSide, 0.dp)
    SectionTitle("Finding pictures online")
    SettingNote("Hold an artist, choose a logo or an icon, then Find online.", note)
    for (source in PictureSource.entries) {
        SettingSwitch("Search ${source.label}", source.name !in choices.skipped) { on ->
            val skipped = if (on) choices.skipped - source.name else choices.skipped + source.name
            save(choices.copy(skipped = skipped))
        }
    }
    val keyed = { next: LogoChoices ->
        save(next)
        // Those not found before may be at the new source.
        LogoMisses(context).retry()
    }
    KeyField("Your fanart.tv key", choices.fanartKey) { keyed(choices.copy(fanartKey = it)) }
    SettingNote("fanart.tv has by far the most. A personal key is free at fanart.tv/get-an-api-key.", note)
    KeyField("Your TheAudioDB key (optional)", choices.audioDbKey) { keyed(choices.copy(audioDbKey = it)) }
    SettingNote("Its free test key is meant for development, so use a key of your own.", note)
    SettingNote("Logos and photos belong to their bands and whoever made them.", note)
}

@Composable
private fun KeyField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 8.dp),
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
