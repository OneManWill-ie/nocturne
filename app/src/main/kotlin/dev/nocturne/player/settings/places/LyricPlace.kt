package dev.nocturne.player.settings.places

import dev.nocturne.library.lyrics.LyricPreference
import dev.nocturne.player.lyrics.ElrcAccess
import dev.nocturne.player.lyrics.LyricTap
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.LyricTiming
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.ResetTiming
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.choose
import dev.nocturne.player.settings.pick
import dev.nocturne.player.settings.remark
import dev.nocturne.player.settings.switch

internal fun lyricSettings(): List<SettingSection> = listOf(showing(), timing(), finding()) + savingSettings()

private val words = Stores.lyrics

private fun showing() =
    SettingSection(
        Place.Lyrics,
        "Showing",
        listOf(
            words.switch("Lyrics over the cover", Field({ it.shown }) { s, v -> s.copy(shown = v) }),
            words.choose(
                "If a song has both, show",
                Field({ it.preference }) { s, v -> s.copy(preference = v) },
                listOf(
                    LyricPreference.MostDetailed to "The most detailed",
                    LyricPreference.EmbeddedFirst to "The one in the song's tags",
                    LyricPreference.FileFirst to "The .lrc or .elrc file",
                ),
            ),
            words.switch(
                "Dim a line once it has been sung, until the next",
                Field({ it.rests }) { s, v -> s.copy(rests = v) },
                "For .elrc lyrics that say where each line ends.",
            ),
            words.pick(
                "Tapping a word (.elrc) plays from",
                Field({ it.tap }) { s, v -> s.copy(tap = v) },
                listOf(LyricTap.Line to "Its line", LyricTap.Word to "That word"),
            ),
            words.switch(
                "Label instrumentals even when lyrics are off",
                Field({ it.labelInstrumentals }) { s, v -> s.copy(labelInstrumentals = v) },
            ),
            words.switch(
                "Read lyrics during scans, so they are quick to search",
                Field({ it.readAhead }) { s, v -> s.copy(readAhead = v) },
            ),
            Entry("Access to .elrc files", "permission all files") { ElrcAccess() },
        ),
    )

private fun timing() =
    SettingSection(
        Place.Lyrics,
        "Timing",
        listOf(
            Entry("Timing of lines", "delay sooner later offset") {
                LyricTiming("Lines", { it.lineDelayMs }) { s, v -> s.copy(lineDelayMs = v) }
            },
            Entry("Timing of words", "delay sooner later offset word-by-word elrc") {
                LyricTiming("Words", { it.wordDelayMs }) { s, v -> s.copy(wordDelayMs = v) }
            },
            Entry("Reset timing") { name -> ResetTiming(name) },
            words.pick(
                "How far one tap of Sooner or Later moves (ms)",
                Field({ it.nudgeMs }) { s, v -> s.copy(nudgeMs = v) },
                NUDGE_STEPS.map { it to "$it" },
            ),
            remark(
                "Finding Sooner and Later",
                "The buttons are under lyrics that have been searched for, or after \"Adjust lyric timing\" " +
                    "in the player's menu. Holding one moves a whole second.",
            ),
        ),
    )

private fun finding() =
    SettingSection(
        Place.Lyrics,
        "Missing lyrics",
        listOf(
            words.switch(
                "A button to find them where a song has none",
                Field({ it.offerFind }) { s, v -> s.copy(offerFind = v) },
                "Looking them up sends the song's title and artist to lrclib.net.",
            ),
            words.switch(
                "Find them by itself for songs played with Nocturne open",
                Field({ it.autoFind }) { s, v -> s.copy(autoFind = v) },
            ),
        ),
    )

@Suppress("MagicNumber") // the choices themselves
private val NUDGE_STEPS = listOf(10, 50, 100, 250, 500)
