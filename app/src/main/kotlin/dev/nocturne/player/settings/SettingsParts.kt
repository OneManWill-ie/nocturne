package dev.nocturne.player.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import dev.nocturne.player.ui.BackRow

/** One page of settings: a back row over a scrolling column. */
@Composable
fun SettingsColumn(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        BackRow(onBack, title)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), content = content)
    }
}

/** One of [options], each a row with a radio button. */
@Composable
fun <T> PageChoices(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    detail: (T) -> String? = { null },
    onSelect: (T) -> Unit,
) {
    for (option in options) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .selectable(option == selected) { onSelect(option) }
                    .padding(SettingSide, ChoiceGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RadioGap),
        ) {
            RadioButton(selected = option == selected, onClick = null)
            Column {
                Text(label(option), style = MaterialTheme.typography.bodyLarge)
                detail(option)?.let { SettingNote(it) }
            }
        }
    }
}

/** A named thing that is on or off; the whole row toggles it. */
@Composable
fun SettingSwitch(
    title: String,
    on: Boolean,
    enabled: Boolean = true,
    note: String = "",
    onChange: (Boolean) -> Unit,
) {
    val row = Modifier.fillMaxWidth().toggleable(on, enabled = enabled, onValueChange = onChange)
    Row(
        modifier = row.padding(SettingSide, ChoiceGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RadioGap),
    ) {
        val words = if (enabled) Modifier.weight(1f) else Modifier.weight(1f).alpha(GREYED)
        Column(words) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (note.isNotEmpty()) SettingNote(note)
        }
        Switch(checked = on, onCheckedChange = null, enabled = enabled)
    }
}

/** A named value with its slider. */
@Composable
fun SettingSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    note: String = "",
    onChange: (Float) -> Unit,
) {
    Column(Modifier.padding(SettingSide, ChoiceGap)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Slider(value = value, onValueChange = onChange, valueRange = range)
        if (note.isNotEmpty()) SettingNote(note)
    }
}

/** A box to type a value in. */
@Composable
fun SettingTextField(
    label: String,
    value: String,
    note: String = "",
    onChange: (String) -> Unit,
) {
    Column(Modifier.padding(SettingSide, ChoiceGap)) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            singleLine = true,
            // A keyboard that "corrects" tag names and addresses breaks them.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        if (note.isNotEmpty()) SettingNote(note)
    }
}

/** A thing to do, or a way to choose it, with how it stands under its name. */
@Composable
internal fun Setting(
    title: String,
    detail: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(SettingSide, LinkGap),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        SettingNote(detail)
    }
}

/** Quieter words under or between settings. */
@Composable
fun SettingNote(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

val SettingSide = 16.dp
internal val ChoiceGap = 8.dp
internal val RadioGap = 12.dp
internal const val GREYED = 0.4f
