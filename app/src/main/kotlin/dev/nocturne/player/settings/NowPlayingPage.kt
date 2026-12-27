package dev.nocturne.player.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.player.nowplaying.TransportChoices
import dev.nocturne.player.nowplaying.TransportStore
import dev.nocturne.player.ui.SectionTitle

/** How the buttons on Now Playing look, and what holding them does. */
@Composable
fun NowPlayingPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { TransportStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    val save = { next: TransportChoices ->
        choices = next
        store.save(next)
    }
    SettingsColumn("Play and skip buttons", onBack) {
        SectionTitle("Look")
        SettingSwitch("Previous and next album buttons", choices.albumButtons) {
            save(choices.copy(albumButtons = it))
        }
        SettingSwitch("Black circles behind the buttons", choices.circles) {
            save(choices.copy(circles = it))
        }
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
