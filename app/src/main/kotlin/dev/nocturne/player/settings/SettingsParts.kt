package dev.nocturne.player.settings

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(on, onValueChange = onChange).padding(SettingSide, ChoiceGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RadioGap),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = null)
    }
}

/** A named value with its slider. */
@Composable
fun SettingSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.padding(SettingSide, ChoiceGap)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Slider(value = value, onValueChange = onChange, valueRange = range)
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
private val ChoiceGap = 8.dp
private val RadioGap = 12.dp
