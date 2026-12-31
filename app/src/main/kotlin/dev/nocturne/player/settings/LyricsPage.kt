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
        SettingSwitch("Dim a line once it has been sung, until the next", settings.rests) {
            store.save(settings.copy(rests = it))
        }
        SettingNote("For .elrc lyrics that say where each line ends.", Modifier.padding(horizontal = SettingSide))
        SectionTitle("Tapping a word (.elrc) plays from")
        PageChoices(LyricTap.entries, settings.tap, ::tapLabel) { store.save(settings.copy(tap = it)) }
        SectionTitle("Timing")
        Timing("Lines", settings.lineDelayMs) { store.save(settings.copy(lineDelayMs = it)) }
        Timing("Words", settings.wordDelayMs) { store.save(settings.copy(wordDelayMs = it)) }
        SettingNote("Word timing applies to word-by-word lyrics (.elrc).", Modifier.padding(horizontal = SettingSide))
        TextButton(onClick = { store.save(settings.copy(lineDelayMs = 0, wordDelayMs = 0)) }) {
            Text("Reset timing")
        }
        NudgeChoices(settings.nudgeMs) { store.save(settings.copy(nudgeMs = it)) }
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
    SavingChoices(settings, save)
}

/** For the buttons under lyrics that can still be saved, which change the lyrics themselves. */
@Composable
private fun NudgeChoices(
    stepMs: Int,
    onPick: (Int) -> Unit,
) {
    SectionTitle("A tap of Sooner or Later moves the lyrics by")
    SettingNote(
        "The buttons are under lyrics that have been searched for, or after \"Adjust lyric timing\" " +
            "in the player's menu. Holding one moves a whole second.",
        Modifier.padding(horizontal = SettingSide),
    )
    PageChoices(NUDGE_STEPS, stepMs, { "$it ms" }, onSelect = onPick)
}

@Suppress("MagicNumber") // the choices themselves
private val NUDGE_STEPS = listOf(10, 50, 100, 250, 500)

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
