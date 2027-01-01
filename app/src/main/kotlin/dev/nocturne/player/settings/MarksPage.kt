package dev.nocturne.player.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.player.library.LocalMarks
import dev.nocturne.player.library.MarkChoices
import dev.nocturne.player.library.MarkStore
import dev.nocturne.player.library.TagRule
import dev.nocturne.player.ui.SectionTitle

/** Which letters follow song titles, and what in a file earns each; changes apply at once. */
@Composable
fun MarksPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { MarkStore(context) }
    val choices = LocalMarks.current
    val save = store::save
    val note = Modifier.padding(SettingSide, 4.dp)
    SettingsColumn("Title marks", onBack) {
        SettingNote("To list more than one tag in a box, separate them with commas.", note)
        SectionTitle("Explicit")
        SettingSwitch("Show E after explicit songs", choices.explicit) { save(choices.copy(explicit = it)) }
        if (choices.explicit) RuleFields(choices.explicitRule) { save(choices.copy(explicitRule = it)) }
        SectionTitle("Clean versions")
        SettingSwitch("Show C after clean versions", choices.clean) { save(choices.copy(clean = it)) }
        if (choices.clean) RuleFields(choices.cleanRule) { save(choices.copy(cleanRule = it)) }
        SectionTitle("Instrumentals")
        SettingSwitch("Show I after instrumentals", choices.instrumental) { save(choices.copy(instrumental = it)) }
        if (choices.instrumental) InstrumentalWays(choices, save)
    }
}

@Composable
private fun InstrumentalWays(
    choices: MarkChoices,
    save: (MarkChoices) -> Unit,
) {
    SettingNote("A song counts as instrumental if any of these is true.", Modifier.padding(SettingSide, 4.dp))
    SettingSwitch("Its lyrics say \"instrumental\"", choices.byLyrics) { save(choices.copy(byLyrics = it)) }
    SettingSwitch("Its title says (Instrumental)", choices.byTitle) { save(choices.copy(byTitle = it)) }
    SettingSwitch("A tag says so", choices.byTag) { save(choices.copy(byTag = it)) }
    if (choices.byTag) RuleFields(choices.instrumentalRule) { save(choices.copy(instrumentalRule = it)) }
}

/** The tag to look at and the value that counts. */
@Composable
private fun RuleFields(
    rule: TagRule,
    change: (TagRule) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(SettingSide, 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // A keyboard that "corrects" tag names breaks them.
        val asTyped = KeyboardOptions(autoCorrectEnabled = false)
        OutlinedTextField(
            value = rule.names,
            onValueChange = { change(rule.copy(names = it)) },
            label = { Text("Tag") },
            singleLine = true,
            keyboardOptions = asTyped,
            modifier = Modifier.weight(TAG_SHARE),
        )
        OutlinedTextField(
            value = rule.value,
            onValueChange = { change(rule.copy(value = it)) },
            label = { Text("Is") },
            singleLine = true,
            keyboardOptions = asTyped,
            modifier = Modifier.weight(1f),
        )
    }
}

private const val TAG_SHARE = 3f
