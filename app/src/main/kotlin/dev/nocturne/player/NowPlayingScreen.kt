package dev.nocturne.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity

/** Single artwork-led screen (spec-ui §2). */
@Composable
fun NowPlayingScreen(
    player: Player,
    nowPlaying: NowPlaying,
    track: TrackEntity?,
    onClose: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Backdrop(track?.path)
        Column(
            modifier = Modifier.fillMaxSize().swipeDown(onClose).safeDrawingPadding().padding(horizontal = Edge),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.Start)) {
                Icon(Glyphs.Down, contentDescription = "Close")
            }
            Cover(player, track?.path, Modifier.weight(1f))
            Titles(nowPlaying)
            SeekBar(player)
            Transport(player, nowPlaying.isPlaying)
            Utilities(player, nowPlaying.repeatMode, track)
        }
    }
}

/** A tiny copy of the cover, stretched, blurred and dimmed. */
@Composable
private fun Backdrop(path: String?) {
    val art = rememberArt(path, BACKDROP_PX) ?: return
    Image(
        bitmap = art.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.fillMaxSize().blur(BackdropBlur),
        contentScale = ContentScale.Crop,
    )
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = BACKDROP_SCRIM)))
}

@Composable
private fun Cover(
    player: Player,
    path: String?,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth().swipeTracks(player), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val sidePx = with(LocalDensity.current) { side.roundToPx() }
        AlbumArt(path = path, sizePx = sidePx, corner = CoverCorner, modifier = Modifier.size(side).aspectRatio(1f))
    }
}

@Composable
private fun Titles(nowPlaying: NowPlaying) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = Edge)) {
        Text(
            text = nowPlaying.title ?: "Not playing",
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = listOfNotNull(displayArtist(nowPlaying.artist), nowPlaying.album).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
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

/** Repeat toggle plus the format readout. */
@Composable
private fun Utilities(
    player: Player,
    repeatMode: Int,
    track: TrackEntity?,
) {
    IconButton(onClick = { player.repeatMode = nextRepeat(repeatMode) }) {
        Icon(
            if (repeatMode == Player.REPEAT_MODE_ONE) Glyphs.RepeatOne else Glyphs.Repeat,
            contentDescription = "Repeat",
            tint =
                if (repeatMode == Player.REPEAT_MODE_OFF) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
        )
    }
    Spacer(Modifier.height(InfoGap))
    Text(
        text = formatInfo(track, rememberProgress(player).durationMs),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = InfoGap),
    )
}

private fun nextRepeat(mode: Int): Int =
    when (mode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
    }

/** "OPUS · 192 kbps": the bitrate is the file average, art and tags included. */
private fun formatInfo(
    track: TrackEntity?,
    durationMs: Long,
): String {
    if (track == null) return ""
    val format = track.path.substringAfterLast('.').uppercase()
    val bitrate = if (durationMs > 0L) " · ${track.sizeBytes * BITS_PER_BYTE / durationMs} kbps" else ""
    return format + bitrate
}

private const val BITS_PER_BYTE = 8
private const val BACKDROP_PX = 32
private const val BACKDROP_SCRIM = 0.65f
private val BackdropBlur = 48.dp
private val Edge = 20.dp
private val CoverCorner = 16.dp
private val PlayButton = 72.dp
private val SkipButton = 56.dp
private val SkipIcon = 32.dp
private val InfoGap = 8.dp
private val Thumb = 14.dp
private val TrackLine = 4.dp
