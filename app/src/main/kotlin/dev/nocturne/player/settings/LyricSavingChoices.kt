package dev.nocturne.player.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nocturne.library.lyrics.USUAL_SWEARS
import dev.nocturne.player.lyrics.LyricSaveAs
import dev.nocturne.player.lyrics.LyricSettings
import dev.nocturne.player.lyrics.LyricTagNames
import dev.nocturne.player.ui.SectionTitle

/** Where looked-up lyrics are saved, and under which tags. */
@Composable
internal fun SavingChoices(
    settings: LyricSettings,
    save: (LyricSettings) -> Unit,
) {
    val note = Modifier.padding(SettingSide, 4.dp)
    SectionTitle("Saving what is found")
    SettingNote(
        "Found lyrics are kept inside Nocturne until saved: with the save button beside the menu " +
            "while they are on screen, or from that menu. Saving needs \"All files access\". " +
            "Lyrics a song already has are only written over by saving a search or a change of " +
            "timing, and you are asked first.",
        note,
    )
    PageChoices(LyricSaveAs.entries, settings.saveAs, ::saveAsLabel) { save(settings.copy(saveAs = it)) }
    if (settings.saveAs != LyricSaveAs.Ask) {
        SettingSwitch("Save them as soon as they are found", settings.autoSave) { save(settings.copy(autoSave = it)) }
    }
    SettingSwitch("Show a save button over unsaved lyrics", settings.saveButton) {
        save(settings.copy(saveButton = it))
    }
    if (settings.saveAs != LyricSaveAs.File) TagNames(settings.tagNames) { save(settings.copy(tagNames = it)) }
    CensoredWords(settings, save)
}

@Composable
private fun CensoredWords(
    settings: LyricSettings,
    save: (LyricSettings) -> Unit,
) {
    val note = Modifier.padding(SettingSide, 4.dp)
    SectionTitle("Censored words")
    SettingSwitch("Put them back when saving (f*** and the like)", settings.restoreWords) {
        save(settings.copy(restoreWords = it))
    }
    if (!settings.restoreWords) return
    SettingNote(
        "What will change is listed before anything is written, and lyrics with such words are " +
            "never saved by themselves. A word is matched by the letters still showing and its length; " +
            "where several fit, the first in this list wins.",
        note,
    )
    OutlinedTextField(
        value = settings.swears ?: USUAL_SWEARS.joinToString(", "),
        onValueChange = { save(settings.copy(swears = it)) },
        label = { Text("Words, likeliest first") },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 4.dp),
    )
    if (settings.swears != null) {
        TextButton(onClick = { save(settings.copy(swears = null)) }) { Text("Use the usual list") }
    }
}

@Composable
private fun TagNames(
    names: LyricTagNames,
    save: (LyricTagNames) -> Unit,
) {
    SectionTitle("Tags to save under")
    TagName("Plain lyrics", names.plain) { save(names.copy(plain = it)) }
    TagName("Line by line (LRC)", names.lines) { save(names.copy(lines = it)) }
    TagName("Word by word (ELRC)", names.words) { save(names.copy(words = it)) }
    SettingNote(
        "In an MP3, LYRICS and UNSYNCEDLYRICS both mean the standard lyrics frame (USLT). " +
            "FLAC, MP3, Ogg and Opus can be written; other songs get a file instead.",
        Modifier.padding(SettingSide, 4.dp),
    )
}

@Composable
private fun TagName(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        // A keyboard that "corrects" tag names breaks them.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 4.dp),
    )
}

private fun saveAsLabel(saveAs: LyricSaveAs): String =
    when (saveAs) {
        LyricSaveAs.File -> "As a .lrc or .elrc file beside the song"
        LyricSaveAs.Tags -> "In the song's tags"
        LyricSaveAs.Ask -> "Ask each time"
    }
