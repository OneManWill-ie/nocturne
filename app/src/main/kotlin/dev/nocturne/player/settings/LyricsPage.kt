package dev.nocturne.player.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.lyrics.LyricPreference
import dev.nocturne.player.lyrics.ElrcAccess
import dev.nocturne.player.lyrics.LyricSettings
import dev.nocturne.player.lyrics.LyricStore
import dev.nocturne.player.lyrics.LyricTap
import dev.nocturne.player.lyrics.rememberLyricSettings
import dev.nocturne.player.lyrics.timingLabel
import dev.nocturne.player.ui.SectionTitle
import kotlin.math.roundToInt

/** Where lyrics come from and how their timing is nudged; changes apply at once. */
@Composable
fun LyricsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { LyricStore(context) }
    val settings = rememberLyricSettings()
    SettingsColumn("Lyrics", onBack) {
        SettingSwitch("Read lyrics during scans, so they are quick to search", settings.readAhead) {
            store.save(settings.copy(readAhead = it))
        }
        SettingSwitch("Label instrumentals even when lyrics are off", settings.labelInstrumentals) {
            store.save(settings.copy(labelInstrumentals = it))
        }
        SectionTitle("If a song has both, show")
        PageChoices(LyricPreference.entries, settings.preference, ::preferenceLabel) {
            store.save(settings.copy(preference = it))
        }
        SectionTitle("Tapping a word (.elrc) plays from")
        PageChoices(LyricTap.entries, settings.tap, ::tapLabel) { store.save(settings.copy(tap = it)) }
        SectionTitle("Timing")
        Timing("Lines", settings.lineDelayMs) { store.save(settings.copy(lineDelayMs = it)) }
        Timing("Words", settings.wordDelayMs) { store.save(settings.copy(wordDelayMs = it)) }
        SettingNote("Word timing applies to word-by-word lyrics (.elrc).", Modifier.padding(horizontal = SettingSide))
        TextButton(onClick = { store.save(settings.copy(lineDelayMs = 0, wordDelayMs = 0)) }) {
            Text("Reset timing")
        }
        ElrcAccess()
        FindingChoices(settings, store::save)
    }
}

/** Looking up lyrics for songs that have none. */
@Composable
private fun FindingChoices(
    settings: LyricSettings,
    save: (LyricSettings) -> Unit,
) {
    val note = Modifier.padding(horizontal = SettingSide)
    SectionTitle("Missing lyrics")
    SettingNote("Looking them up sends the song's title and artist to lrclib.net.", note)
    SettingSwitch("A button to find them where a song has none", settings.offerFind) {
        save(settings.copy(offerFind = it))
    }
    SettingSwitch("Find them by itself for songs played with Nocturne open", settings.autoFind) {
        save(settings.copy(autoFind = it))
    }
    SectionTitle("Keep what is found")
    PageChoices(listOf(true, false), settings.saveBeside, ::placeLabel) { save(settings.copy(saveBeside = it)) }
    SettingNote("Without \"All files access\" they are kept inside Nocturne. Yours are never replaced.", note)
}

private fun placeLabel(beside: Boolean): String = if (beside) "Beside the song, as .lrc or .elrc" else "Inside Nocturne"

private fun preferenceLabel(preference: LyricPreference): String =
    when (preference) {
        LyricPreference.MostDetailed -> "The most detailed"
        LyricPreference.EmbeddedFirst -> "The one in the song's tags"
        LyricPreference.FileFirst -> "The .lrc or .elrc file"
    }

private fun tapLabel(tap: LyricTap): String =
    when (tap) {
        LyricTap.Line -> "The start of its line"
        LyricTap.Word -> "That word"
    }

@Composable
private fun Timing(
    title: String,
    value: Int,
    onChange: (Int) -> Unit,
) {
    SettingSlider("$title: ${timingLabel(value)}", value.toFloat(), -RANGE_MS..RANGE_MS) {
        onChange((it / STEP_MS).roundToInt() * STEP_MS)
    }
}

private const val STEP_MS = 50
private const val RANGE_MS = 3000f
