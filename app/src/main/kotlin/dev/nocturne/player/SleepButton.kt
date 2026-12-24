package dev.nocturne.player

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.playback.sleep.Sleep
import dev.nocturne.playback.sleep.SleepChoices
import dev.nocturne.playback.sleep.SleepStore
import dev.nocturne.playback.sleep.SleepTimer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * The row's buttons as chosen. A running sleep timer brings its button back,
 * so that it can always be stopped.
 */
@Composable
fun rememberRowButtons(): List<NowButton> {
    val context = LocalContext.current
    val chosen = remember(context) { NowButtonChoices(context).shown }
    val sleep by SleepTimer.running.collectAsState()
    return if (sleep == null || NowButton.Sleep in chosen) chosen else chosen + NowButton.Sleep
}

/** The moon on Now Playing; lit, and counting down, while a timer runs. */
@Composable
fun SleepButton() {
    val sleep by SleepTimer.running.collectAsState()
    var asking by remember { mutableStateOf(false) }
    val tint =
        if (sleep == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
    IconButton(onClick = { asking = true }) {
        Icon(Glyphs.Moon, contentDescription = "Sleep timer", tint = tint)
    }
    if (asking) SleepDialog(sleep) { asking = false }
}

/** "Stops in 14:20", for the line under the buttons; null with no timer. */
@Composable
fun sleepNote(): String? {
    val sleep by SleepTimer.running.collectAsState()
    var now by remember(sleep) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(sleep) {
        while (sleep != null) {
            now = SystemClock.elapsedRealtime()
            delay(TICK_MS)
        }
    }
    return sleep?.let { described(it, now) }
}

private fun described(
    sleep: Sleep,
    now: Long,
): String {
    val left = sleep.remainingMs(now)
    return when {
        left == null || left == 0L -> "Stops after this song"
        else -> "Stops in ${formatTime(left)}"
    }
}

@Composable
private fun SleepDialog(
    running: Sleep?,
    onDone: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { SleepStore(context) }
    var choices by remember { mutableStateOf(store.load()) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Sleep timer") },
        text = { SleepForm(choices, onChange = { choices = it }, onDone = onDone) },
        confirmButton = {
            TextButton(onClick = {
                store.save(choices)
                SleepTimer.start(choices)
                onDone()
            }) { Text("Start") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (running != null) SleepTimer.cancel()
                onDone()
            }) { Text(if (running == null) "Cancel" else "Turn off") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun SleepForm(
    choices: SleepChoices,
    onChange: (SleepChoices) -> Unit,
    onDone: () -> Unit,
) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Gap)) {
        val unit = if (choices.minutes == 1) "minute" else "minutes"
        Text("Stop in ${choices.minutes} $unit", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
            for (minutes in QUICK_MINUTES) {
                FilterChip(
                    selected = choices.minutes == minutes,
                    onClick = { onChange(choices.copy(minutes = minutes)) },
                    label = { Text("$minutes") },
                )
            }
        }
        Slider(
            value = choices.minutes.toFloat(),
            onValueChange = { onChange(choices.copy(minutes = it.roundToInt())) },
            valueRange = 1f..MOST_MINUTES,
        )
        ToggleLine("Let the last song finish", choices.finishSong) { onChange(choices.copy(finishSong = it)) }
        if (!choices.finishSong) {
            Text("Fade out", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                for (seconds in FADES) {
                    FilterChip(
                        selected = choices.fadeSeconds == seconds,
                        onClick = { onChange(choices.copy(fadeSeconds = seconds)) },
                        label = { Text(if (seconds == 0) "Off" else "$seconds s") },
                    )
                }
            }
        }
        TextButton(onClick = {
            SleepTimer.atEndOfSong()
            onDone()
        }) { Text("Or stop when this song ends") }
    }
}

@Composable
private fun ToggleLine(
    text: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(on, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = null)
    }
}

@Suppress("MagicNumber") // the choices offered
private val QUICK_MINUTES = listOf(15, 30, 45, 60, 90)

@Suppress("MagicNumber")
private val FADES = listOf(0, 5, 10, 30)

private const val MOST_MINUTES = 180f
private const val TICK_MS = 500L
private val Gap = 8.dp
