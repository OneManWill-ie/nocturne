package dev.nocturne.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.dsp.ReplayGainMode
import dev.nocturne.dsp.ReplayGainSettings
import dev.nocturne.dsp.ReplayGainSource
import dev.nocturne.playback.ReplayGainStore
import java.util.Locale
import kotlin.math.roundToInt

/** The saved settings, kept current while the caller is on screen. */
@Composable
fun rememberReplayGainSettings(): ReplayGainSettings {
    val context = LocalContext.current
    val store = remember(context) { ReplayGainStore(context) }
    var settings by remember { mutableStateOf(store.load()) }
    DisposableEffect(store) {
        val unwatch = store.watch { settings = it }
        onDispose { unwatch() }
    }
    return settings
}

/** "−6.2 dB", with a sign on anything that isn't zero. */
fun formatDb(db: Double): String {
    val tenths = (db * TENTHS_PER_DB).roundToInt()
    val sign = if (tenths > 0) "+" else ""
    return sign + String.format(Locale.getDefault(), "%.1f dB", tenths / TENTHS_PER_DB)
}

/** spec-replaygain §4; every change applies to what is playing. */
@Composable
fun ReplayGainDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { ReplayGainStore(context) }
    val settings = rememberReplayGainSettings()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ReplayGain") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DialogChoices(ReplayGainMode.entries, settings.mode, ::modeLabel) {
                    store.save(settings.copy(mode = it))
                }
                DialogHeading("Which gain")
                DialogChoices(ReplayGainSource.entries, settings.source, ::sourceLabel) {
                    store.save(settings.copy(source = it))
                }
                Preamp("Preamp", settings.preampDb) { store.save(settings.copy(preampDb = it)) }
                Preamp("Preamp for songs without ReplayGain", settings.untaggedPreampDb) {
                    store.save(settings.copy(untaggedPreampDb = it))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun modeLabel(mode: ReplayGainMode): String =
    when (mode) {
        ReplayGainMode.Off -> "Don't apply"
        ReplayGainMode.Apply -> "Apply gain"
        ReplayGainMode.ApplyPreventClip -> "Apply gain and prevent clipping"
    }

private fun sourceLabel(source: ReplayGainSource): String =
    when (source) {
        ReplayGainSource.Track -> "Track"
        ReplayGainSource.Album -> "Album"
        ReplayGainSource.Auto -> "Auto (album while an album plays through)"
    }

@Composable
fun DialogHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
fun <T> DialogChoices(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    for (option in options) {
        Row(
            modifier = Modifier.fillMaxWidth().selectable(option == selected) { onSelect(option) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RadioGap),
        ) {
            RadioButton(selected = option == selected, onClick = { onSelect(option) })
            Text(label(option))
        }
    }
}

@Composable
private fun Preamp(
    title: String,
    value: Float,
    onChange: (Float) -> Unit,
) {
    DialogHeading("$title: ${formatDb(value.toDouble())}")
    Slider(
        value = value,
        onValueChange = { onChange((it * TENTHS_PER_DB).roundToInt() / TENTHS_PER_DB) },
        valueRange = -PREAMP_RANGE_DB..PREAMP_RANGE_DB,
    )
}

private const val PREAMP_RANGE_DB = 16f
private const val TENTHS_PER_DB = 10f
private val RadioGap = 4.dp
