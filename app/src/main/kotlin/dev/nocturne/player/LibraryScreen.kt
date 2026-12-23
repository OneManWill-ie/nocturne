@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.trackToMediaItem

/**
 * M3 library browse: a track list (title/artist) + mini-player.
 * Tapping a track plays the whole library from that position.
 */
@Composable
fun LibraryScreen(
    controller: MediaController?,
    tracks: List<TrackEntity>,
    isScanning: Boolean,
    onScan: () -> Unit,
) {
    val nowPlaying = rememberNowPlaying(controller)

    // safeDrawing: targetSdk 35 is edge-to-edge, keep clear of the system bars
    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        if (tracks.isEmpty()) {
            EmptyState(isScanning = isScanning, onScan = onScan, modifier = Modifier.weight(1f))
        } else {
            LibraryHeader(trackCount = tracks.size, isScanning = isScanning, onScan = onScan)
            LazyColumn(modifier = Modifier.weight(1f)) {
                itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                    TrackRow(
                        track = track,
                        isCurrent = nowPlaying.mediaId == track.id.toString(),
                        onClick = {
                            controller?.let { c ->
                                val items = tracks.map(::trackToMediaItem)
                                c.setMediaItems(items, index, 0L)
                                c.prepare()
                                c.play()
                            }
                        },
                    )
                }
            }
        }
        MiniPlayer(controller = controller, nowPlaying = nowPlaying)
    }
}

@Composable
private fun EmptyState(
    isScanning: Boolean,
    onScan: () -> Unit,
    modifier: Modifier,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            if (isScanning) {
                CircularProgressIndicator()
                Text(text = "Scanning...", style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(text = "No music found", style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onScan) { Text(text = "Scan Music folder") }
            }
        }
    }
}

/** What the UI shows about the session, as one observable value. */
private data class NowPlaying(
    val mediaId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val hasQueue: Boolean = false,
)

private fun Player.nowPlaying() =
    NowPlaying(
        mediaId = currentMediaItem?.mediaId,
        title = currentMediaItem?.mediaMetadata?.title?.toString(),
        artist = currentMediaItem?.mediaMetadata?.artist?.toString(),
        isPlaying = isPlaying,
        hasQueue = mediaItemCount > 0,
    )

@Composable
private fun rememberNowPlaying(controller: MediaController?): NowPlaying {
    var nowPlaying by remember { mutableStateOf(NowPlaying()) }
    DisposableEffect(controller) {
        val listener =
            object : Player.Listener {
                override fun onEvents(
                    player: Player,
                    events: Player.Events,
                ) {
                    nowPlaying = player.nowPlaying()
                }
            }
        controller?.addListener(listener)
        nowPlaying = controller?.nowPlaying() ?: NowPlaying()
        onDispose { controller?.removeListener(listener) }
    }
    return nowPlaying
}

@Composable
private fun LibraryHeader(
    trackCount: Int,
    isScanning: Boolean,
    onScan: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenPadding, vertical = RowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$trackCount tracks",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = onScan, enabled = !isScanning) {
            Text(text = if (isScanning) "Scanning..." else "Rescan")
        }
    }
}

@Composable
private fun TrackRow(
    track: TrackEntity,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = ScreenPadding, vertical = RowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color =
                    if (isCurrent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist ?: UNKNOWN,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MiniPlayer(
    controller: MediaController?,
    nowPlaying: NowPlaying,
) {
    if (controller != null && nowPlaying.hasQueue) {
        Surface(tonalElevation = SurfaceElevation) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenPadding, vertical = RowPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Gap),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = nowPlaying.title ?: NOT_PLAYING,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = nowPlaying.artist ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = { if (nowPlaying.isPlaying) controller.pause() else controller.play() },
                ) { Text(text = if (nowPlaying.isPlaying) "Pause" else "Play") }
                Button(onClick = { controller.seekToNextMediaItem() }) { Text(text = "Next") }
            }
        }
    }
}

private const val UNKNOWN = "Unknown artist"
private const val NOT_PLAYING = "Not playing"
private val ScreenPadding = 16.dp
private val RowPadding = 8.dp
private val Gap = 12.dp
private val SurfaceElevation = 3.dp
