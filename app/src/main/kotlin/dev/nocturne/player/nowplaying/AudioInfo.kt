package dev.nocturne.player.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.kilohertz
import dev.nocturne.player.files.rememberFileFacts
import dev.nocturne.player.settings.formatDb
import java.util.Locale

/** Everything about the file that's playing, and what is being done to its volume. */
@Composable
fun AudioInfoDialog(
    track: TrackEntity,
    player: Player,
    appliedDb: Double?,
    onDismiss: () -> Unit,
) {
    val durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: track.durationMs ?: 0L
    val file = rememberFileFacts(track)
    val resolution = file?.resolution
    val stream = streamFacts(player)
    val rows =
        listOfNotNull(
            "File" to track.path.substringAfterLast('/'),
            "Folder" to track.folder.removePrefix("/storage/emulated/0/"),
            "Format" to describedFormat(codecName(track.path, stream.mimeType, file), audioFormat(player)),
            resolution?.let { "Bit depth" to "${it.bits}-bit" },
            "Size" to String.format(Locale.getDefault(), "%.1f MB", track.sizeBytes / BYTES_PER_MB),
            averageKbps(file?.audioBytes ?: track.sizeBytes, durationMs)?.let { "Average bitrate" to it },
            "Track gain" to gainAndPeak(track.rgTrackGain, track.rgTrackPeak),
            "Album gain" to gainAndPeak(track.rgAlbumGain, track.rgAlbumPeak),
            "Applied now" to (appliedDb?.let(::formatDb) ?: "Nothing (ReplayGain is off)"),
        )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audio info") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Gap)) {
                for ((label, value) in rows) InfoRow(label, value)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

internal fun streamFacts(player: Player): StreamFacts {
    val format = audioFormat(player) ?: return StreamFacts()
    return StreamFacts(format.sampleMimeType, format.sampleRate.takeIf { it > 0 })
}

/** The stream being decoded, once the player knows it. */
private fun audioFormat(player: Player): Format? =
    player.currentTracks.groups
        .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
        ?.getTrackFormat(0)

private fun describedFormat(
    codec: String,
    format: Format?,
): String {
    val parts = mutableListOf(codec)
    val rate = format?.sampleRate ?: Format.NO_VALUE
    if (rate != Format.NO_VALUE) parts += kilohertz(rate)
    when (val channels = format?.channelCount ?: Format.NO_VALUE) {
        Format.NO_VALUE -> Unit
        1 -> parts += "mono"
        2 -> parts += "stereo"
        else -> parts += "$channels channels"
    }
    return parts.joinToString(" · ")
}

private fun gainAndPeak(
    gain: Double?,
    peak: Double?,
): String {
    if (gain == null) return "Not tagged"
    val shownPeak = peak?.let { String.format(Locale.getDefault(), ", peak %.3f", it) }.orEmpty()
    return formatDb(gain) + shownPeak
}

private const val BYTES_PER_MB = 1_000_000.0
private val Gap = 8.dp
