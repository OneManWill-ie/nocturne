package dev.nocturne.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.nocturne.dsp.LoudnessTags
import dev.nocturne.dsp.ReplayGainMode
import dev.nocturne.dsp.gainToDb
import dev.nocturne.dsp.replayGain
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.Resolution
import dev.nocturne.playback.shuffleQueue

/** Single artwork-led screen (spec-ui §2). Its vertical drags belong to the sheet. */
@Suppress("LongParameterList")
@Composable
fun NowPlayingScreen(
    player: Player,
    nowPlaying: NowPlaying,
    byId: Map<String, TrackEntity>,
    actions: TrackActions,
    onClose: () -> Unit,
    onShowQueue: () -> Unit,
    onArtist: (TrackEntity) -> Unit,
    onAlbum: (TrackEntity) -> Unit,
    onMenu: (TrackEntity) -> Unit,
    /** The menu in the corner, about where the song belongs. */
    onMore: (TrackEntity) -> Unit,
    /** The library's albums, for the album buttons to move through. */
    albums: List<TrackGroup>,
) {
    val track = byId[nowPlaying.mediaId]
    Box(modifier = Modifier.fillMaxSize()) {
        Backdrop()
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = Edge),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TopRow(onClose) { track?.let(onMore) }
            val buttons = rememberRowButtons()
            val saved = rememberLyricSettings()
            // Without its button there would be no way to put lyrics away.
            val lyrics = if (NowButton.Lyrics in buttons) saved else saved.copy(shown = false)
            // Edge to edge, so a tilted cover isn't cut off at the page's margins.
            TrackPager(player, nowPlaying, Modifier.weight(1f).bleed(Edge), { pose(coverPose(it)) }) { mediaId ->
                CoverSquare { square ->
                    val path = byId[mediaId]?.path
                    CoverOrLyrics(
                        path,
                        lyrics,
                        square,
                        cover = { Cover(path, onShowQueue) { byId[mediaId]?.let(onMenu) } },
                    ) { LyricsCover(path, player, mediaId == nowPlaying.mediaId, lyrics, Modifier.fillMaxSize()) }
                }
            }
            Titles(
                nowPlaying,
                onArtist = { track?.let(onArtist) },
                onAlbum = { track?.let(onAlbum) },
            )
            SeekBar(player)
            Transport(player, nowPlaying.isPlaying, byId, albums)
            if (track != null && LocalAppearance.current.stars) {
                StarBar(rating = track.rating, onRate = { actions.rate(track, it) })
            }
            val mode = nowPlaying.repeatMode
            ButtonRow(buttons) { RowButton(it, player, mode, track, byId, actions, saved, onShowQueue) }
            InfoLine(player, track, byId)
        }
    }
}

/** Close on the left, the song's menu on the right. */
@Composable
private fun TopRow(
    onClose: () -> Unit,
    onMore: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        IconButton(onClick = onClose) { Icon(Glyphs.Down, contentDescription = "Close") }
        IconButton(onClick = onMore) { Icon(Glyphs.More, contentDescription = "More") }
    }
}

/** The square in the middle of a pager page that the cover or the lyrics fill. */
@Composable
private fun CoverSquare(content: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = Edge), Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        content(Modifier.size(side).aspectRatio(1f).clip(RoundedCornerShape(CoverCorner)))
    }
}

/** The picture itself; tapping it opens the queue, holding it the song's menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cover(
    path: String?,
    onTap: () -> Unit,
    onHold: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidePx = with(LocalDensity.current) { maxWidth.roundToPx() }
        val touches = Modifier.fillMaxSize().combinedClickable(onClick = onTap, onLongClick = onHold)
        AlbumArt(path, sidePx, CoverCorner, touches)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class) // thumb and track slots; long press
@Composable
private fun SeekBar(player: Player) {
    val progress by rememberBarProgress(player)
    // While dragging, the thumb follows the finger rather than the player.
    var dragged by remember { mutableStateOf<Float?>(null) }
    val fraction = dragged ?: progress.fraction
    Slider(
        value = fraction,
        onValueChange = { dragged = it },
        onValueChangeFinished = {
            dragged?.let { player.seekTo((it * progress.durationMs).toLong()) }
            dragged = null
        },
        thumb = { Box(Modifier.size(Thumb).background(MaterialTheme.colorScheme.primary, CircleShape)) },
        track = {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(TrackLine),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        },
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val shown = (fraction * progress.durationMs).toLong()
        // Held, the time gone by takes the song back to its start.
        Text(
            formatTime(shown),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.combinedClickable(onClick = {}, onLongClick = { player.seekTo(0) }),
        )
        Text(formatTime(progress.durationMs), style = MaterialTheme.typography.labelMedium)
    }
}

/** The chosen buttons, spread across. */
@Composable
private fun ButtonRow(
    buttons: List<NowButton>,
    button: @Composable (NowButton) -> Unit,
) {
    Row(Modifier.widthIn(max = UtilitiesWidth).fillMaxWidth(), Arrangement.SpaceEvenly) {
        for (one in buttons) button(one)
    }
    Spacer(Modifier.height(InfoGap))
}

@Suppress("LongParameterList") // what any of the buttons needs
@Composable
private fun RowButton(
    button: NowButton,
    player: Player,
    repeatMode: Int,
    track: TrackEntity?,
    byId: Map<String, TrackEntity>,
    actions: TrackActions,
    lyrics: LyricSettings,
    onShowQueue: () -> Unit,
) {
    when (button) {
        // Shuffle here reorders the whole queue around the current track.
        NowButton.Shuffle ->
            IconButton(onClick = { player.shuffleQueue(wholeQueue = true) { byId[it.toString()] } }) {
                Icon(Glyphs.Shuffle, contentDescription = "Shuffle")
            }
        NowButton.Repeat -> RepeatButton(player, repeatMode)
        NowButton.Favorite -> if (track != null) FavoriteButton(track, actions.setFavorite)
        NowButton.Lyrics -> LyricsButton(lyrics, rememberInstrumental(track?.path, lyrics))
        NowButton.Queue ->
            IconButton(onClick = onShowQueue) { Icon(Glyphs.Queue, contentDescription = "Queue") }
        NowButton.Sleep -> SleepButton()
    }
}

/** The format readout, or the sleep timer while one runs. Tapping it says everything. */
@Composable
private fun InfoLine(
    player: Player,
    track: TrackEntity?,
    byId: Map<String, TrackEntity>,
) {
    var asking by remember { mutableStateOf(false) }
    val applied = appliedGainDb(player, byId)
    if (asking && track != null) AudioInfoDialog(track, player, applied) { asking = false }
    val resolution = rememberResolution(track)
    val flacLine = LocalAppearance.current.flacLine
    val length = rememberProgress(player).durationMs
    Text(
        text = sleepNote() ?: formatInfo(track, length, applied, resolution, flacLine),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.clickable { asking = true }.padding(bottom = InfoGap),
    )
}

/**
 * "OPUS · 192 kbps · −6.2 dB", or for FLAC "FLAC · 24-bit / 96 kHz". The
 * bitrate is the file's average, art and tags included.
 */
internal fun formatInfo(
    track: TrackEntity?,
    durationMs: Long,
    gainDb: Double?,
    resolution: Resolution? = null,
    flacLine: FlacLine = FlacLine.Resolution,
): String {
    if (track == null) return ""
    val format = track.path.substringAfterLast('.').uppercase()
    val bitrate = "${track.sizeBytes * BITS_PER_BYTE / durationMs.coerceAtLeast(1)} kbps".takeIf { durationMs > 0 }
    val detail =
        when {
            resolution == null -> listOf(bitrate)
            flacLine == FlacLine.Resolution -> listOf(resolution.label)
            flacLine == FlacLine.Bitrate -> listOf(bitrate)
            else -> listOf(resolution.label, bitrate)
        }
    return (listOf(format) + detail + gainDb?.let(::formatDb)).filterNotNull().joinToString(" · ")
}

/** What the player is applying to the current song, or null when ReplayGain is off. */
@Composable
private fun appliedGainDb(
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

private const val BITS_PER_BYTE = 8
private val Edge = 20.dp
private val UtilitiesWidth = 380.dp
private val CoverCorner = 16.dp
private val InfoGap = 8.dp
private val Thumb = 14.dp
private val TrackLine = 4.dp
