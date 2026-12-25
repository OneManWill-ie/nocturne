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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
        icon = { Icon(Glyphs.Moon, contentDescription = null) },
        title = { Text(sleepNote() ?: "Sleep timer: off") },
        text = { SleepForm(choices, onChange = { choices = it }, onDone = onDone) },
        confirmButton = {
            TextButton(onClick = {
                store.save(choices)
                SleepTimer.start(choices)
                onDone()
            }) { Text("OK") }
        },
        dismissButton = {
            Row {
                TextButton(
                    enabled = running != null,
                    onClick = {
                        SleepTimer.cancel()
                        onDone()
                    },
                ) { Text("Turn off") }
                TextButton(onClick = onDone) { Text("Cancel") }
            }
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
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Gap),
    ) {
        Text("${choices.minutes} min", style = MaterialTheme.typography.headlineSmall)
        SleepDial(choices.minutes) { onChange(choices.copy(minutes = it)) }
        TickLine("Play last song to end", choices.finishSong) { onChange(choices.copy(finishSong = it)) }
        if (!choices.finishSong) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                Text("Fade out", Modifier.align(Alignment.CenterVertically))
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
private fun TickLine(
    text: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(on, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap),
    ) {
        Checkbox(checked = on, onCheckedChange = null)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Suppress("MagicNumber")
private val FADES = listOf(0, 5, 10, 30)

private const val TICK_MS = 500L
private val Gap = 8.dp
