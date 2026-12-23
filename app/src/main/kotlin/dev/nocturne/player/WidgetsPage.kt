package dev.nocturne.player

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
import dev.nocturne.playback.widget.WidgetLook
import dev.nocturne.playback.widget.WidgetStore
import dev.nocturne.playback.widget.redrawWidgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** How the large home-screen widget looks. */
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
                "These are for the large cover widget.",
            Modifier.padding(SettingSide, 8.dp),
        )
        SectionTitle("Show")
        SettingSwitch("Song title", look.title) { save(look.copy(title = it)) }
        SettingSwitch("Artist", look.artist) { save(look.copy(artist = it)) }
        SettingSwitch("Place in the queue", look.place) { save(look.copy(place = it)) }
        SectionTitle("Cover")
        SettingSwitch("Darken the bottom so words show", look.shade) { save(look.copy(shade = it)) }
        SettingSwitch("Show the whole cover, without trimming", look.whole) { save(look.copy(whole = it)) }
    }
}
