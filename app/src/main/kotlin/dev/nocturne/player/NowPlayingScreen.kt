package dev.nocturne.player

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.nocturne.dsp.LoudnessTags
import dev.nocturne.dsp.ReplayGainMode
import dev.nocturne.dsp.gainToDb
import dev.nocturne.dsp.replayGain
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.db.TrackEntity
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
) {
    val track = byId[nowPlaying.mediaId]
    Box(modifier = Modifier.fillMaxSize()) {
        Backdrop()
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = Edge),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.Start)) {
                Icon(Glyphs.Down, contentDescription = "Close")
            }
            val lyrics = rememberLyricSettings()
            // Edge to edge, so a tilted cover isn't cut off at the page's margins.
            TrackPager(player, nowPlaying, Modifier.weight(1f).bleed(Edge), { pose(coverPose(it)) }) { mediaId ->
                CoverSquare { square ->
                    val path = byId[mediaId]?.path
                    Crossfade(targetState = lyrics.shown, modifier = square, label = "lyrics") { shown ->
                        if (shown) {
                            LyricsCover(path, player, mediaId == nowPlaying.mediaId, lyrics, Modifier.fillMaxSize())
                        } else {
                            Cover(path, onShowQueue)
                        }
                    }
                }
            }
            Titles(
                nowPlaying,
                onArtist = { track?.let(onArtist) },
                onAlbum = { track?.let(onAlbum) },
            )
            SeekBar(player)
            Transport(player, nowPlaying.isPlaying)
            if (track != null) StarBar(rating = track.rating, onRate = { actions.rate(track, it) })
            Utilities(player, nowPlaying.repeatMode, track, byId, actions) {
                LyricsButton(lyrics)
                SleepButton()
            }
        }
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

/** The picture itself; tapping it opens the queue. */
@Composable
private fun Cover(
    path: String?,
    onTap: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidePx = with(LocalDensity.current) { maxWidth.roundToPx() }
        AlbumArt(path, sidePx, CoverCorner, Modifier.fillMaxSize().clickable(onClick = onTap))
    }
}

@Composable
private fun Titles(
    nowPlaying: NowPlaying,
    onArtist: () -> Unit,
    onAlbum: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = Edge)) {
        Text(
            text = nowPlaying.title ?: "Not playing",
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Each name leads to its own page.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Link(displayArtist(nowPlaying.artist), onArtist, Modifier.weight(1f, fill = false))
            nowPlaying.album?.let {
                Text(" · ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Link(it, onAlbum, Modifier.weight(1f, fill = false))
            }
        }
    }
}

@Composable
private fun Link(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clickable(onClick = onClick).padding(vertical = InfoGap),
    )
}

@OptIn(ExperimentalMaterial3Api::class) // thumb and track slots
@Composable
private fun SeekBar(player: Player) {
    val progress = rememberProgress(player)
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
        Text(formatTime(shown), style = MaterialTheme.typography.labelMedium)
        Text(formatTime(progress.durationMs), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Transport(
    player: Player,
    isPlaying: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Edge),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { player.seekToPrevious() }, modifier = Modifier.size(SkipButton)) {
            Icon(Glyphs.Previous, contentDescription = "Previous", modifier = Modifier.size(SkipIcon))
        }
        FilledIconButton(
            onClick = { if (isPlaying) player.pause() else player.play() },
            shape = CircleShape,
            modifier = Modifier.size(PlayButton),
        ) {
            Icon(
                if (isPlaying) Glyphs.Pause else Glyphs.Play,
                contentDescription = if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(SkipIcon),
            )
        }
        IconButton(onClick = { player.seekToNextMediaItem() }, modifier = Modifier.size(SkipButton)) {
            Icon(Glyphs.Next, contentDescription = "Next", modifier = Modifier.size(SkipIcon))
        }
    }
}

/** Shuffle and repeat, plus the format readout. */
@Suppress("LongParameterList")
@Composable
private fun Utilities(
    player: Player,
    repeatMode: Int,
    track: TrackEntity?,
    byId: Map<String, TrackEntity>,
    actions: TrackActions,
    extra: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Edge)) {
        // Shuffle here reorders the whole queue around the current track.
        IconButton(onClick = { player.shuffleQueue(wholeQueue = true) { byId[it.toString()] } }) {
            Icon(Glyphs.Shuffle, contentDescription = "Shuffle")
        }
        RepeatButton(player, repeatMode)
        if (track != null) FavoriteButton(track, actions.setFavorite)
        extra()
    }
    Spacer(Modifier.height(InfoGap))
    Text(
        text = sleepNote() ?: formatInfo(track, rememberProgress(player).durationMs, appliedGainDb(player, byId)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = InfoGap),
    )
}

/** "OPUS · 192 kbps · −6.2 dB": the bitrate is the file average, art and tags included. */
private fun formatInfo(
    track: TrackEntity?,
    durationMs: Long,
    gainDb: Double?,
): String {
    if (track == null) return ""
    val format = track.path.substringAfterLast('.').uppercase()
    val bitrate = if (durationMs > 0L) " · ${track.sizeBytes * BITS_PER_BYTE / durationMs} kbps" else ""
    val gain = if (gainDb != null) " · ${formatDb(gainDb)}" else ""
    return format + bitrate + gain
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
private val CoverCorner = 16.dp
private val PlayButton = 72.dp
private val SkipButton = 56.dp
private val SkipIcon = 32.dp
private val InfoGap = 8.dp
private val Thumb = 14.dp
private val TrackLine = 4.dp
