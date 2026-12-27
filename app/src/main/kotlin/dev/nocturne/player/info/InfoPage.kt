package dev.nocturne.player.info

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.kilohertz
import dev.nocturne.player.files.FileFacts
import dev.nocturne.player.files.rememberFileFacts
import dev.nocturne.player.nowplaying.averageKbps
import dev.nocturne.player.nowplaying.codecName
import dev.nocturne.player.nowplaying.formatTime
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.Glyphs

/** A song's file and tags, with buttons to its analysis and its folder. */
@Composable
fun InfoPage(
    track: TrackEntity,
    /** The ReplayGain being applied to it now, when it is the one playing. */
    appliedDb: Double?,
    links: InfoLinks,
    onAnalyse: () -> Unit,
    onClose: () -> Unit,
) {
    val details = rememberTrackDetails(track)
    val file = rememberFileFacts(track)
    Column {
        BackRow(onClose, "Info and tags") {
            IconButton(onClick = onAnalyse) { Icon(Glyphs.Analysis, contentDescription = "Audio analysis") }
            links.folder?.let { open ->
                IconButton(onClick = open) { Icon(Glyphs.Folder, contentDescription = "Go to folder") }
            }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FileSection(track, details, file, links)
            Gains(track, appliedDb)
            PlayedFields(track.path)
            TagSection(track, details, links)
        }
    }
}

@Composable
private fun FileSection(
    track: TrackEntity,
    details: TrackDetails,
    file: FileFacts?,
    links: InfoLinks,
) {
    val open = links.folder
    Text(
        track.path.removePrefix("/storage/emulated/0/"),
        style = MaterialTheme.typography.bodyMedium,
        textDecoration = if (open == null) null else TextDecoration.Underline,
        modifier = if (open == null) Modifier else Modifier.clickable(onClick = open),
    )
    Text(
        summary(track, details, file),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** "OPUS · 4:03 · 48 kHz · Stereo · 185 kbps · 5.5 MB". */
private fun summary(
    track: TrackEntity,
    details: TrackDetails,
    file: FileFacts?,
): String {
    val shape = details.shape
    val length = shape?.durationMs ?: track.durationMs ?: C.TIME_UNSET
    val resolution = file?.resolution
    val rate = resolution?.sampleRate ?: shape?.sampleRate
    return listOfNotNull(
        codecName(track.path, shape?.mimeType, file),
        length.takeIf { it > 0 }?.let(::formatTime),
        rate?.let(::kilohertz),
        resolution?.let { "${it.bits}-bit" },
        shape?.let { InfoText.channels(it.channels) },
        file?.let { averageKbps(it.audioBytes, length) },
        InfoText.megabytes(track.sizeBytes),
    ).joinToString(" · ")
}

@Composable
private fun Gains(
    track: TrackEntity,
    appliedDb: Double?,
) {
    Fields { share ->
        Field("Track gain", tagged(track.rgTrackGain, track.rgTrackPeak), share)
        Field("Album gain", tagged(track.rgAlbumGain, track.rgAlbumPeak), share)
    }
    if (appliedDb != null) Field("Applied to it now", InfoText.gain(appliedDb))
}

private fun tagged(
    gain: Double?,
    peak: Double?,
): String? = gain?.let { InfoText.gain(it) + peak?.let { p -> "\npeak " + "%.3f".format(p) }.orEmpty() }

@Composable
private fun TagSection(
    track: TrackEntity,
    details: TrackDetails,
    links: InfoLinks,
) {
    Field("Title", track.title)
    Fields { share ->
        Field("Track", track.trackNumber?.toString(), share)
        Field("Disc", listOfNotNull(track.discNumber?.toString(), track.discName).joinToString(" · "), share)
        LinkField("Year", links.year, share)
    }
    LinkField("Genre", links.genres)
    LinkField("Artist", links.artists)
    LinkField("Album", links.album)
    LinkField("Album artist", links.albumArtists)
    Field("Composer", details.tags["COMPOSER"]?.joinToString("; "))
    Field("Cover art", details.cover)
    Field("Comment", details.tags[InfoText.commentTag(details.tags)]?.joinToString("\n"))
    for ((name, value) in InfoText.otherTags(details.tags)) Field(name, value)
}
