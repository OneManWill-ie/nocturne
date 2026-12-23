package dev.nocturne.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.lyrics.LyricPreference
import kotlin.math.roundToInt

/** Where lyrics come from and how their timing is nudged; changes apply at once. */
@Composable
fun LyricsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { LyricStore(context) }
    val settings = rememberLyricSettings()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lyrics") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DialogHeading("If a song has both, show")
                DialogChoices(LyricPreference.entries, settings.preference, ::preferenceLabel) {
                    store.save(settings.copy(preference = it))
                }
                DialogHeading("Tapping a word (.elrc) plays from")
                DialogChoices(LyricTap.entries, settings.tap, ::tapLabel) { store.save(settings.copy(tap = it)) }
                Timing("Lines", settings.lineDelayMs) { store.save(settings.copy(lineDelayMs = it)) }
                Timing("Words", settings.wordDelayMs) { store.save(settings.copy(wordDelayMs = it)) }
                Text(
                    "Word timing applies to word-by-word lyrics (.elrc).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ElrcAccess()
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = {
            TextButton(onClick = { store.save(settings.copy(lineDelayMs = 0, wordDelayMs = 0)) }) {
                Text("Reset timing")
            }
        },
    )
}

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
    DialogHeading("$title: ${timingLabel(value)}")
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange((it / STEP_MS).roundToInt() * STEP_MS) },
        valueRange = -RANGE_MS..RANGE_MS,
    )
}

private const val STEP_MS = 50
private const val RANGE_MS = 3000f
