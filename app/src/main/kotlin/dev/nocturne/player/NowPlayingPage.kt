package dev.nocturne.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** What holding the buttons on Now Playing does. */
@Composable
fun NowPlayingPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { HoldStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    val save = { next: HoldChoices ->
        choices = next
        store.save(next)
    }
    SettingsColumn("Now Playing buttons", onBack) {
        SectionTitle("Holding a button")
        SettingSwitch("Hold Play to stop and go back to the start", choices.playStops) {
            save(choices.copy(playStops = it))
        }
        SettingSwitch("Hold Previous or Next to wind", choices.skipWinds) {
            save(choices.copy(skipWinds = it))
        }
        if (choices.skipWinds) {
            SectionTitle("Winding speed")
            PageChoices(SPEEDS, choices.windSpeed, ::speedLabel) { save(choices.copy(windSpeed = it)) }
        }
    }
}

private fun speedLabel(speed: Int): String =
    when (speed) {
        SPEEDS.first() -> "Gentle"
        SPEEDS.last() -> "Fast"
        else -> "Medium"
    }

@Suppress("MagicNumber") // the speeds offered
private val SPEEDS = listOf(5, 10, 25)
