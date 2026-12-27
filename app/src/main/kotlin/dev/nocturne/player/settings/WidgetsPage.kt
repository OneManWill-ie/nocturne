package dev.nocturne.player.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.playback.widget.SmallButton
import dev.nocturne.playback.widget.WidgetLook
import dev.nocturne.playback.widget.WidgetStore
import dev.nocturne.playback.widget.redrawWidgets
import dev.nocturne.player.ui.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** How the home-screen cover widgets look. */
@Composable
fun WidgetsPage(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { WidgetStore(context) }
    val scope = rememberCoroutineScope()
    var look by remember { mutableStateOf(store.look()) }
    val save = { next: WidgetLook ->
        look = next
        store.saveLook(next)
        scope.launch(Dispatchers.IO) { redrawWidgets(context) }
        Unit
    }
    SettingsColumn("Widgets", onBack) {
        SettingNote(
            "Add a widget from your home screen: hold an empty spot, then Widgets, then Nocturne. " +
                "These are for the two cover widgets.",
            Modifier.padding(SettingSide, 8.dp),
        )
        SectionTitle("Small cover: play and pause button")
        val small = look.small
        PageChoices(SmallButton.entries, small.button, ::buttonLabel) {
            save(look.copy(small = small.copy(button = it)))
        }
        SettingSwitch("Keep the small cover square", small.square) { save(look.copy(small = small.copy(square = it))) }
        SectionTitle("Large cover: show")
        SettingSwitch("Song title", look.title) { save(look.copy(title = it)) }
        SettingSwitch("Artist", look.artist) { save(look.copy(artist = it)) }
        SettingSwitch("Place in the queue", look.place) { save(look.copy(place = it)) }
        SectionTitle("Cover pictures")
        SettingSwitch("Darken the bottom of the large one so words show", look.shade) { save(look.copy(shade = it)) }
        SettingSwitch("Show the whole cover, without trimming", look.whole) { save(look.copy(whole = it)) }
    }
}

private fun buttonLabel(button: SmallButton): String =
    when (button) {
        SmallButton.None -> "None, only the cover"
        SmallButton.Corner -> "In the corner"
        SmallButton.Middle -> "In the middle"
    }
