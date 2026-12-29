package dev.nocturne.player.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nocturne.player.pictures.PictureChoices
import dev.nocturne.player.pictures.PictureShelf
import dev.nocturne.player.pictures.PictureStore
import dev.nocturne.player.ui.SectionTitle

/** Icons of artists and playlists, and where a chosen picture is saved. */
@Composable
fun PictureSettings() {
    val context = LocalContext.current
    val store = remember(context) { PictureStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    val save = { next: PictureChoices ->
        choices = next
        store.save(next)
    }
    val note = Modifier.padding(SettingSide, 0.dp)
    SectionTitle("Saving")
    SettingSwitch("Save artists' pictures in their folders", choices.artistsBeside) {
        save(choices.copy(artistsBeside = it))
    }
    SettingNote("As icon.png or logo.png, so they travel with a sync. Off, only Nocturne has them.", note)
    SettingSwitch("Save playlists' pictures beside them", choices.playlistsBeside) {
        save(choices.copy(playlistsBeside = it))
    }
    SettingNote("Named as the playlist file is. Off, only Nocturne has them.", note)
    SettingSwitch("Ask before replacing a picture file", choices.askToReplace) {
        save(choices.copy(askToReplace = it))
    }
    SettingNote("Off, the file is left alone and the new picture is kept in Nocturne.", note)
    SectionTitle("Icons")
    SettingSwitch("Use an artist's icon at the top of their page", choices.onArtistPage) {
        save(choices.copy(onArtistPage = it))
    }
    SettingNote("Hold an artist or playlist to choose an icon.", note)
    SettingSwitch("No grey behind see-through icons", choices.clearIcons) {
        save(choices.copy(clearIcons = it))
        PictureShelf.changed()
    }
    SettingNote("They are sized by what is drawn, so a round one matches the round covers.", note)
    SectionTitle("Searching the web")
    OutlinedTextField(
        value = choices.searchAddress,
        onValueChange = { save(choices.copy(searchAddress = it)) },
        label = { Text("Search with") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 8.dp),
    )
    SettingNote("An https address with {q} where the words go. Emptied, Google Images is used.", note)
}
