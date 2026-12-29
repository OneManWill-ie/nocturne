@file:Suppress("MatchingDeclarationName") // the line and what it is made from

package dev.nocturne.player.nowplaying

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import dev.nocturne.dsp.LoudnessTags
import dev.nocturne.dsp.ReplayGainMode
import dev.nocturne.dsp.gainToDb
import dev.nocturne.dsp.replayGain
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.kilohertz
import dev.nocturne.player.files.FileFacts
import dev.nocturne.player.files.rememberFileFacts
import dev.nocturne.player.settings.formatDb
import dev.nocturne.player.settings.rememberReplayGainSettings
import dev.nocturne.player.ui.Appearance
import dev.nocturne.player.ui.FlacLine
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.LossyLine

/** The stream being played, as far as the player can say. */
data class StreamFacts(
    val mimeType: String? = null,
    val sampleRate: Int? = null,
)

private val CODECS =
    mapOf(
        MimeTypes.AUDIO_AAC to "AAC",
        MimeTypes.AUDIO_ALAC to "ALAC",
        MimeTypes.AUDIO_FLAC to "FLAC",
        MimeTypes.AUDIO_MPEG to "MP3",
        MimeTypes.AUDIO_OPUS to "OPUS",
        MimeTypes.AUDIO_VORBIS to "VORBIS",
    )

private const val BITS_PER_BYTE = 8

internal fun streamFacts(player: Player): StreamFacts {
    val format =
        player.currentTracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
            ?.getTrackFormat(0)
            ?: return StreamFacts()
    return StreamFacts(format.sampleMimeType, format.sampleRate.takeIf { it > 0 })
}

/**
 * The format readout, or the sleep timer while one runs, and a swipe away the
 * song to come. Tapping the readout says everything.
 */
@Composable
internal fun InfoLine(
    player: Player,
    track: TrackEntity?,
    byId: Map<String, TrackEntity>,
    onInfo: (TrackEntity) -> Unit,
    onQueue: () -> Unit,
) {
    val applied = appliedGainDb(player, byId)
    val file = rememberFileFacts(track)
    val appearance = LocalAppearance.current
    val length = rememberProgress(player).durationMs
    val stream = streamFacts(player)
    val format = sleepNote() ?: formatInfo(track, length, applied, file, stream, appearance)
    val next = rememberNextId(player)?.let(byId::get)
    InfoPager { panel ->
        when (panel) {
            InfoPanel.Format ->
                PanelLine(onClick = { track?.let(onInfo) }) {
                    Text(
                        text = format,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            InfoPanel.UpNext -> UpNextLine(next, onQueue)
        }
    }
}

/** What the player is applying to the current song, or null when ReplayGain is off. */
@Composable
internal fun appliedGainDb(
    player: Player,
    byId: Map<String, TrackEntity>,
): Double? {
    val settings = rememberReplayGainSettings()
    val index = player.currentMediaItemIndex

    fun track(at: Int) = if (at in 0 until player.mediaItemCount) byId[player.getMediaItemAt(at).mediaId] else null

    val current = track(index)
    if (current == null || settings.mode == ReplayGainMode.Off) return null
    val album = albumKey(current)
    val shares =
        album != null &&
            listOf(track(index - 1), track(index + 1)).any { it != null && albumKey(it) == album }
    val tags = LoudnessTags(current.rgTrackGain, current.rgTrackPeak, current.rgAlbumGain, current.rgAlbumPeak)
    return gainToDb(replayGain(tags, settings, shares))
}

/** The codec by its usual name, which the file's extension doesn't always tell. */
internal fun codecName(
    path: String,
    mimeType: String?,
    file: FileFacts?,
): String {
    val extension = path.substringAfterLast('.').uppercase()
    return CODECS[mimeType]
        ?: when (extension) {
            "M4A", "M4B", "MP4" ->
                when {
                    file == null -> extension
                    file.resolution != null -> "ALAC"
                    else -> "AAC"
                }
            "AIF" -> "AIFF"
            else -> extension
        }
}

/** The file's average over the sound alone. */
internal fun averageKbps(
    audioBytes: Long,
    durationMs: Long,
): String? = if (durationMs > 0) "${audioBytes * BITS_PER_BYTE / durationMs} kbps" else null

/**
 * "OPUS · 48 kHz · 206 kbps · −6.2 dB", or for lossless files
 * "FLAC · 24-bit / 96 kHz". Until the file has been read, only its format.
 */
@Suppress("LongParameterList") // everything the line is made from
internal fun formatInfo(
    track: TrackEntity?,
    durationMs: Long,
    gainDb: Double?,
    file: FileFacts?,
    stream: StreamFacts = StreamFacts(),
    appearance: Appearance = Appearance(),
): String {
    if (track == null) return ""
    val detail = file?.let { detail(it, stream, durationMs, appearance) }.orEmpty()
    val parts = listOf(codecName(track.path, stream.mimeType, file)) + detail + gainDb?.let(::formatDb)
    return parts.filterNotNull().joinToString(" · ")
}

private fun detail(
    file: FileFacts,
    stream: StreamFacts,
    durationMs: Long,
    appearance: Appearance,
): List<String?> {
    val bitrate = averageKbps(file.audioBytes, durationMs)
    val resolution = file.resolution
    if (resolution == null) {
        val rate = stream.sampleRate?.let(::kilohertz)
        return when (appearance.lossyLine) {
            LossyLine.Both -> listOf(rate, bitrate)
            LossyLine.Bitrate -> listOf(bitrate)
            LossyLine.SampleRate -> listOf(rate)
        }
    }
    return when (appearance.flacLine) {
        FlacLine.Resolution -> listOf(resolution.label)
        FlacLine.Bitrate -> listOf(bitrate)
        FlacLine.Both -> listOf(resolution.label, bitrate)
    }
}
