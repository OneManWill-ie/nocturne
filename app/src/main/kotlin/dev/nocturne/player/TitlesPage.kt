package dev.nocturne.player

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** A translated or original title beside the song's on Now Playing. */
@Composable
fun TitlesPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { TitleStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    val save = { next: TitleChoices ->
        choices = next
        store.save(next)
    }
    SettingsColumn("Translated titles", onBack) {
        SettingSwitch("Show a second title, in grey", choices.shown) { save(choices.copy(shown = it)) }
        SettingNote(
            "Taken from the song's own tags, such as TRANSLATEDTITLE or ORIGINALTITLE. " +
                "Songs without them look as usual, unless looked up below.",
            Modifier.padding(SettingSide, 0.dp),
        )
        if (choices.shown) {
            TitleOnline(choices, save)
            TitleFormats(choices, save)
            TitleTiming(choices, save)
            TitlePreview(choices)
        }
    }
}

@Composable
private fun TitleOnline(
    choices: TitleChoices,
    save: (TitleChoices) -> Unit,
) {
    SectionTitle("Looking online")
    SettingSwitch("Find missing translations on MusicBrainz", choices.lookUp) { save(choices.copy(lookUp = it)) }
    SettingNote(
        "Sends the title and artist of the song that's on to musicbrainz.org. It only has titles " +
            "people have entered there, so many songs will have none.",
        Modifier.padding(SettingSide, 0.dp),
    )
    if (choices.lookUp) {
        SettingSwitch("Look up titles in the Latin alphabet too", choices.lookUpLatin) {
            save(choices.copy(lookUpLatin = it))
        }
        SettingSwitch("With no translation, show the romanised spelling", choices.romanised) {
            save(choices.copy(romanised = it))
        }
        SettingSwitch("Save found translations into the songs' files", choices.saveToFile) {
            save(choices.copy(saveToFile = it))
        }
        SettingNote(
            "Adds a TRANSLATEDTITLE tag to FLAC, MP3, Ogg and Opus files that have none, once a song has been " +
                "shown on Now Playing. A wrong match stays in the file until you edit it.",
            Modifier.padding(SettingSide, 0.dp),
        )
        if (choices.saveToFile) WriteAccess()
    }
}

@Composable
private fun TitleFormats(
    choices: TitleChoices,
    save: (TitleChoices) -> Unit,
) {
    SectionTitle("What shows")
    val chosen = Arrangements.firstOrNull { it?.title == choices.title && it.aside == choices.aside }
    PageChoices(Arrangements, chosen, { it?.label.orEmpty() }) {
        if (it != null) save(choices.copy(title = it.title, aside = it.aside))
    }
    SettingNote("Or write your own, as on the Last.fm page.", Modifier.padding(SettingSide, 0.dp))
    FormatField("Title", choices.title, TitleChoices.TITLE, titlePresets) { save(choices.copy(title = it)) }
    FormatField("Beside it, in grey", choices.aside, presets = titlePresets) { save(choices.copy(aside = it)) }
}

@Composable
private fun TitleTiming(
    choices: TitleChoices,
    save: (TitleChoices) -> Unit,
) {
    SectionTitle("When")
    PageChoices(TitleWhen.entries, choices.showWhen, { it.label }) { save(choices.copy(showWhen = it)) }
    FormatField("Only if this is non-empty", choices.onlyIf, presets = onlyPresets) {
        save(choices.copy(onlyIf = it))
    }
}

@Composable
private fun TitlePreview(choices: TitleChoices) {
    val playing = LocalCover.current ?: return
    val own = rememberFileTags(playing) ?: return
    val usual = own["TITLE"]?.firstOrNull() ?: own["FILENAME"]?.firstOrNull().orEmpty()
    val shown = titled(usual, rememberTitleTags(playing, usual, choices), choices)
    SectionTitle("For the song that's on")
    Text(
        listOfNotNull(shown.title, shown.aside).joinToString("   "),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(SettingSide, 4.dp),
    )
}

private class Arrangement(val label: String, val title: String, val aside: String)

private val Arrangements: List<Arrangement?> =
    listOf(
        Arrangement("Title, then its translation", TitleChoices.TITLE, TitleChoices.TRANSLATED),
        Arrangement("Title, then the original", TitleChoices.TITLE, TitleChoices.ORIGINAL),
        Arrangement("Original, then its translation", TitleChoices.ORIGINAL, TitleChoices.TRANSLATED),
    )

private val titlePresets =
    listOf(
        "Title" to TitleChoices.TITLE,
        "Translated title" to TitleChoices.TRANSLATED,
        "Original title" to TitleChoices.ORIGINAL,
        "Translated, then original" to "%translatedtitle%[ / %originaltitle%]",
        "Romanised title" to "%romanizedtitle%",
        "Subtitle" to "%subtitle%",
        "Title sort name" to "%titlesort%",
    )

private val onlyPresets =
    listOf(
        "No condition" to "",
        "Japanese songs" to "%language=jpn%",
        "Songs with a translate tag" to "%translate%",
    )
