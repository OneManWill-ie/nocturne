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
import dev.nocturne.playback.PlayFade
import dev.nocturne.playback.PlaybackChoices
import dev.nocturne.playback.PlaybackStore
import dev.nocturne.player.ui.SectionTitle

/** How playing, skipping and seeking behave. */
@Composable
fun PlaybackPage(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { PlaybackStore(context) }
    var choices by remember { mutableStateOf(store.load()) }

    fun change(next: PlaybackChoices) {
        choices = next
        store.save(next)
    }

    SettingsColumn("Skipping and fades", onBack) {
        SectionTitle("Previous button")
        PageChoices(listOf(false, true), choices.previousRestarts, ::previousLabel) {
            change(choices.copy(previousRestarts = it))
        }
        SectionTitle("Fade on play and pause")
        PageChoices(PlayFade.entries, choices.fade, ::fadeName) { change(choices.copy(fade = it)) }
        SettingSwitch("Ease the sound in after a seek", choices.softSeek) { change(choices.copy(softSeek = it)) }
        SectionTitle("Headset button")
        SettingSwitch("Press twice for next, three times for previous", choices.headsetPresses) {
            change(choices.copy(headsetPresses = it))
        }
        SettingNote("One press plays or pauses.", Modifier.padding(SettingSide, 0.dp))
    }
}

private fun previousLabel(restarts: Boolean): String =
    if (restarts) "Restarts a song more than 5 seconds in" else "Goes to the previous song"

private fun fadeName(fade: PlayFade): String =
    when (fade) {
        PlayFade.Off -> "Off"
        PlayFade.Quick -> "Quick"
        PlayFade.Gentle -> "Gentle"
    }
