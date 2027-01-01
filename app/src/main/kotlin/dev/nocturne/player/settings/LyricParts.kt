package dev.nocturne.player.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.lyrics.USUAL_SWEARS
import dev.nocturne.player.lyrics.LyricSettings
import dev.nocturne.player.lyrics.LyricStore
import dev.nocturne.player.lyrics.rememberLyricSettings
import dev.nocturne.player.lyrics.timingLabel
import kotlin.math.roundToInt

/** How much later or sooner one kind of highlight shows. */
@Composable
internal fun LyricTiming(
    title: String,
    get: (LyricSettings) -> Int,
    set: (LyricSettings, Int) -> LyricSettings,
) {
    val context = LocalContext.current.applicationContext
    val settings = rememberLyricSettings()
    val value = get(settings)
    SettingSlider("$title: ${timingLabel(value)}", value.toFloat(), -RANGE_MS..RANGE_MS) {
        LyricStore(context).save(set(settings, (it / STEP_MS).roundToInt() * STEP_MS))
    }
}

@Composable
internal fun ResetTiming(title: String) {
    val context = LocalContext.current.applicationContext
    val settings = rememberLyricSettings()
    TextButton(onClick = { LyricStore(context).save(settings.copy(lineDelayMs = 0, wordDelayMs = 0)) }) {
        Text(title)
    }
}

/** The words looked for behind stars, likeliest first. */
@Composable
internal fun SwearList() {
    val context = LocalContext.current.applicationContext
    val settings = rememberLyricSettings()
    val save = { next: LyricSettings -> LyricStore(context).save(next) }
    Column {
        SettingNote(
            "What will change is listed before anything is written, and lyrics with such words are " +
                "never saved by themselves. A word is matched by the letters still showing and its length; " +
                "where several fit, the first in this list wins.",
            Modifier.padding(SettingSide, 4.dp),
        )
        OutlinedTextField(
            value = settings.swears ?: USUAL_SWEARS.joinToString(", "),
            onValueChange = { save(settings.copy(swears = it)) },
            label = { Text("Words, most likely first") },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().padding(SettingSide, 4.dp),
        )
        if (settings.swears != null) {
            TextButton(onClick = { save(settings.copy(swears = null)) }) { Text("Use the default list") }
        }
    }
}

private const val STEP_MS = 50
private const val RANGE_MS = 3000f
