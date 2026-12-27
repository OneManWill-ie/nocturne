package dev.nocturne.player.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.scan.ScanStatus
import kotlinx.coroutines.delay

/** A strip above the mini-player: how far a scan has got, then how it went. */
@Composable
fun ScanCard(
    status: ScanStatus,
    onDismiss: () -> Unit,
    atBottom: Boolean,
) {
    // A clean result puts itself away; trouble stays until it has been read.
    LaunchedEffect(status.running, status.troubled) {
        if (!status.running && !status.troubled) {
            delay(CLEAN_STAYS_MS)
            onDismiss()
        }
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        val inside = if (atBottom) Modifier.navigationBarsPadding() else Modifier
        Column(inside.padding(16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (status.running) Running(status) else Finished(status, onDismiss)
        }
    }
}

@Composable
private fun Running(status: ScanStatus) {
    val counting = status.total == 0
    val count = if (counting) "Looking... ${status.done} found" else "${status.done} of ${status.total}"
    Text("Scanning library · $count", style = MaterialTheme.typography.bodyMedium)
    if (counting) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(progress = { status.done.toFloat() / status.total }, Modifier.fillMaxWidth())
    }
    Quiet(status.current.ifEmpty { status.log.last() }, lines = 1)
}

@Composable
private fun Finished(
    status: ScanStatus,
    onDismiss: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Scan finished", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onDismiss) { Text("Dismiss") }
    }
    for (line in status.log.takeLast(LOG_SHOWN)) Quiet(line, lines = 2)
}

@Composable
private fun Quiet(
    text: String,
    lines: Int,
) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

private const val CLEAN_STAYS_MS = 6_000L
private const val LOG_SHOWN = 8
