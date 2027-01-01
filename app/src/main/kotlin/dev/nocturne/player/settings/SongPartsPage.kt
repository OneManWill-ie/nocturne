package dev.nocturne.player.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.player.library.PartsChoices
import dev.nocturne.player.library.PartsLook
import dev.nocturne.player.library.SongParts
import dev.nocturne.player.ui.SectionTitle

/** Grouping the parts of a longer song on album pages, and the tags that say which they are. */
@Composable
fun SongPartsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val choices = SongParts.choices
    val save = { next: PartsChoices -> SongParts.set(context, next) }
    val note = Modifier.padding(SettingSide, 4.dp)
    SettingsColumn("Songs in parts", onBack) {
        SettingSwitch("Group a long song's parts on album pages", choices.on) { save(choices.copy(on = it)) }
        SettingNote(
            "Where songs that follow one another share a name for the whole and each has a name for its " +
                "part, the whole's name heads them and each goes by its part's.",
            note,
        )
        if (choices.on) {
            SectionTitle("Look")
            PageChoices(PartsLook.entries, choices.look, { it.label }, { it.detail }) { save(choices.copy(look = it)) }
            SettingSwitch("Show the time the whole song takes", choices.total) { save(choices.copy(total = it)) }
            SectionTitle("Tags")
            TagBox("Tag naming the whole song", choices.wholeTag) { save(choices.copy(wholeTag = it)) }
            TagBox("Tag naming the part", choices.partTag) { save(choices.copy(partTag = it)) }
            SettingNote("To list more than one tag in a box, separate them with commas.", note)
        }
    }
}

@Composable
internal fun TagBox(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        // A keyboard that "corrects" tag names breaks them.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 4.dp),
    )
}
