package dev.nocturne.player.settings.places

import dev.nocturne.player.lyrics.LyricSaveAs
import dev.nocturne.player.lyrics.LyricSettings
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.SwearList
import dev.nocturne.player.settings.choose
import dev.nocturne.player.settings.current
import dev.nocturne.player.settings.remark
import dev.nocturne.player.settings.switch

private val words = Stores.lyrics

internal fun savingSettings() = listOf(saving(), savingTags(), censored())

private fun saving() =
    SettingSection(
        Place.Lyrics,
        "Saving what is found",
        listOf(
            remark(
                "How found lyrics are saved",
                "Found lyrics stay inside Nocturne until you save them, with the save button beside the " +
                    "menu while they are on screen, or from the menu itself. Saving needs \"All files access\". " +
                    "Lyrics a song already has are only replaced when you save a new search result or a " +
                    "timing change, and you are asked first.",
            ),
            words.choose(
                "Save lyrics",
                Field({ it.saveAs }) { s, v -> s.copy(saveAs = v) },
                listOf(
                    LyricSaveAs.File to "As a .lrc or .elrc file beside the song",
                    LyricSaveAs.Tags to "In the song's tags",
                    LyricSaveAs.Ask to "Ask each time",
                ),
            ),
            words.switch(
                "Save them as soon as they are found",
                Field({ it.autoSave }) { s, v -> s.copy(autoSave = v) },
                only = { it.saveAs != LyricSaveAs.Ask },
            ),
            words.switch(
                "Show a save button over unsaved lyrics",
                Field({ it.saveButton }) { s, v -> s.copy(saveButton = v) },
            ),
        ),
    )

private fun inTags(settings: LyricSettings): Boolean = settings.saveAs != LyricSaveAs.File

private fun savingTags() =
    SettingSection(
        Place.Lyrics,
        "Tags to save under",
        listOf(
            words.text(
                "Tag for plain lyrics",
                Field({ it.tagNames.plain }) { s, v -> s.copy(tagNames = s.tagNames.copy(plain = v)) },
                only = ::inTags,
            ),
            words.text(
                "Tag for line by line (LRC)",
                Field({ it.tagNames.lines }) { s, v -> s.copy(tagNames = s.tagNames.copy(lines = v)) },
                only = ::inTags,
            ),
            words.text(
                "Tag for word by word (ELRC)",
                Field({ it.tagNames.words }) { s, v -> s.copy(tagNames = s.tagNames.copy(words = v)) },
                "In an MP3, LYRICS and UNSYNCEDLYRICS both mean the standard lyrics frame (USLT). " +
                    "FLAC, MP3, Ogg and Opus can be written; other songs get a file instead.",
                only = ::inTags,
            ),
        ),
    )

private fun censored() =
    SettingSection(
        Place.Lyrics,
        "Censored words",
        listOf(
            words.switch(
                "Put censored words back when saving (f*** and the like)",
                Field({ it.restoreWords }) { s, v -> s.copy(restoreWords = v) },
            ),
            Entry("Words to put back", "swears profanity list", shown = { words.current().restoreWords }) {
                SwearList()
            },
        ),
    )
