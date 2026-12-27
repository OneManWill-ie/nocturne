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
import dev.nocturne.playback.sleep.SleepStore
import dev.nocturne.player.ui.SectionTitle

/** How the sleep timer ends; the time itself is set from the player. */
@Composable
fun SleepFadePage(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { SleepStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    SettingsColumn("Sleep timer", onBack) {
        SectionTitle("Fade out")
        PageChoices(FADES, choices.fadeSeconds, ::fadeLabel) {
            choices = choices.copy(fadeSeconds = it)
            store.save(choices)
        }
        SettingNote(
            "Used when the timer stops in the middle of a song, and from the next time it is started.",
            Modifier.padding(SettingSide, 0.dp),
        )
    }
}

private fun fadeLabel(seconds: Int): String = if (seconds == 0) "Off" else "$seconds seconds"

@Suppress("MagicNumber") // the lengths offered
private val FADES = listOf(0, 5, 10, 30)
