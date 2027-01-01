package dev.nocturne.player.settings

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
import dev.nocturne.player.art.LocalCover
import dev.nocturne.player.files.rememberFileTags
import dev.nocturne.player.nowplaying.TitleChoices
import dev.nocturne.player.nowplaying.TitleSource
import dev.nocturne.player.nowplaying.TitleStore
import dev.nocturne.player.nowplaying.TitleWhen
import dev.nocturne.player.nowplaying.rememberTitleTags
import dev.nocturne.player.nowplaying.titled
import dev.nocturne.player.ui.SectionTitle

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
        SettingSwitch("Use translated and original titles", choices.shown) { save(choices.copy(shown = it)) }
        SettingNote(
            "Read from the song's own tags. One can be the big title and another sit beside it, in grey. " +
                "Songs without them look as usual, unless looked up below.",
            Modifier.padding(SettingSide, 0.dp),
        )
        if (choices.shown) {
            TitleSourceChoices("Translated title", choices.translated, TitleChoices.TRANSLATED) {
                save(choices.copy(translated = it))
            }
            TitleSourceChoices("Original title", choices.original, TitleChoices.ORIGINAL) {
                save(choices.copy(original = it))
            }
            OwnTitle(choices, save)
            TitleOnline(choices, save)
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
private fun TitleSourceChoices(
    name: String,
    source: TitleSource,
    usual: String,
    change: (TitleSource) -> Unit,
) {
    SectionTitle(name)
    SettingSwitch("Read it", source.read) { change(source.copy(read = it)) }
    if (source.read) {
        PageChoices(listOf(false, true), source.main, ::placeName) { change(source.copy(main = it)) }
        FormatField("Its tag", source.format, usual, titlePresets) { change(source.copy(format = it)) }
    }
}

private fun placeName(main: Boolean): String = if (main) "As the big title" else "Beside the title, in grey"

@Composable
private fun OwnTitle(
    choices: TitleChoices,
    save: (TitleChoices) -> Unit,
) {
    SectionTitle("The song's own title")
    FormatField("Its tag", choices.title, TitleChoices.TITLE, titlePresets) { save(choices.copy(title = it)) }
    SettingNote(
        "When a translated or original title is the big one, this sits beside it, unless another " +
            "tag is set to go there. If both are set as the big title, the original wins.",
        Modifier.padding(SettingSide, 0.dp),
    )
}

@Composable
private fun TitleTiming(
    choices: TitleChoices,
    save: (TitleChoices) -> Unit,
) {
    SectionTitle("When the grey one shows")
    PageChoices(TitleWhen.entries, choices.showWhen, { it.label }) { save(choices.copy(showWhen = it)) }
    FormatField("Only when this tag isn't empty", choices.onlyIf, presets = onlyPresets) {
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

private val titlePresets =
    listOf(
        "Title" to TitleChoices.TITLE,
        "Translated title" to TitleChoices.TRANSLATED,
        "Original title" to TitleChoices.ORIGINAL,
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
