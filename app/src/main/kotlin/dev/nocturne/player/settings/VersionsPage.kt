package dev.nocturne.player.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.isUsablePattern
import dev.nocturne.player.library.AlbumVersions
import dev.nocturne.player.library.VersionSettings
import dev.nocturne.player.ui.SectionTitle

/** Showing one version of an album where there are several, and telling which are which. */
@Composable
fun VersionsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = AlbumVersions.settings
    val save = { next: VersionSettings -> AlbumVersions.set(context, next) }
    var words by remember { mutableStateOf(false) }
    if (words) return VersionWordsPage(settings, save) { words = false }
    val note = Modifier.padding(SettingSide, 4.dp)
    SettingsColumn("Album versions", onBack) {
        SettingNote(
            "Albums by one artist whose names differ only by a version, such as \"(Deluxe)\", show as one. " +
                "The album's page has the others to change to.",
            note,
        )
        SettingSwitch("Group them on artist pages", settings.onArtistPages) { save(settings.copy(onArtistPages = it)) }
        if (settings.onArtistPages) {
            SettingSwitch("Leave their songs out of the artist's song list too", settings.hideSongs) {
                save(settings.copy(hideSongs = it))
            }
        }
        SettingSwitch("Group them in the Albums tab", settings.inAlbumsTab) { save(settings.copy(inAlbumsTab = it)) }
        if (settings.isOn) {
            SectionTitle("Which to show")
            Setting("Version words", settings.words.joinToString(", ")) { words = true }
            Matching(settings, save)
        }
    }
}

/** Where in a name the version word is looked for. */
@Composable
private fun Matching(
    settings: VersionSettings,
    save: (VersionSettings) -> Unit,
) {
    val note = Modifier.padding(SettingSide, 4.dp)
    SectionTitle("Where to look")
    SettingSwitch("Use a pattern of my own", settings.byPattern) { save(settings.copy(byPattern = it)) }
    if (settings.byPattern) {
        TagBox("Pattern (regular expression)", settings.pattern) { save(settings.copy(pattern = it)) }
        val advice =
            if (isUsablePattern(settings.pattern)) {
                "The match is removed from the name, and the version word is looked for in its first group."
            } else {
                "That isn't a regular expression yet, so nothing is grouped."
            }
        SettingNote(advice, note)
    } else {
        for ((bracket, label) in bracketLabels) {
            SettingSwitch(label, bracket in settings.brackets) { on ->
                val next = if (on) settings.brackets + bracket else settings.brackets.filter { it != bracket }
                save(settings.copy(brackets = next))
            }
        }
    }
}

private val bracketLabels = listOf('(' to "In ( )", '[' to "In [ ]", '{' to "In { }")
