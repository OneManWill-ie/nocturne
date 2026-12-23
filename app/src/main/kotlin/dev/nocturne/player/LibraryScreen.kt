@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.addToQueue
import dev.nocturne.playback.playNext

/** The track list. Tap plays the library from there; long-press offers queueing. */
@Suppress("LongParameterList") // screen state plus its one action
@Composable
fun LibraryScreen(
    controller: MediaController?,
    tracks: List<TrackEntity>,
    currentId: String?,
    isScanning: Boolean,
    onScan: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier = modifier.fillMaxSize().safeDrawingPadding()) {
        if (tracks.isEmpty()) {
            EmptyState(isScanning = isScanning, onScan = onScan, modifier = Modifier.weight(1f))
            return@Column
        }
        LibraryHeader(trackCount = tracks.size, isScanning = isScanning, onScan = onScan)
        var menuFor by remember { mutableStateOf<TrackEntity?>(null) }
        menuFor?.let { TrackMenu(it, controller, onDismiss = { menuFor = null }) }
        LazyColumn(modifier = Modifier.weight(1f)) {
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = currentId == track.id.toString(),
                    onClick = { controller?.playAll(tracks, index) },
                    onLongClick = { menuFor = track },
                )
            }
        }
    }
}

@Composable
private fun TrackMenu(
    track: TrackEntity,
    controller: MediaController?,
    onDismiss: () -> Unit,
) {
    @Composable
    fun action(
        label: String,
        run: MediaController.() -> Unit,
    ) = TextButton(
        onClick = {
            controller?.run()
            onDismiss()
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(label) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                action("Play next") { playNext(track) }
                action("Add to queue") { addToQueue(track) }
            }
        },
        confirmButton = {},
    )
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

@Composable
private fun LibraryHeader(
    trackCount: Int,
    isScanning: Boolean,
    onScan: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = ScreenPadding, end = Gap, top = Gap, bottom = Gap),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Tracks", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "$trackCount songs",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onScan, enabled = !isScanning) {
            Text(text = if (isScanning) "Scanning..." else "Rescan")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackRow(
    track: TrackEntity,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val thumbnailPx = with(LocalDensity.current) { Thumbnail.roundToPx() }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(ScreenPadding, RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap),
    ) {
        AlbumArt(path = track.path, sizePx = thumbnailPx, corner = Corner, modifier = Modifier.size(Thumbnail))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(displayArtist(track.artist), track.album).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val ScreenPadding = 16.dp
private val RowPadding = 8.dp
private val Gap = 12.dp
private val Thumbnail = 52.dp
private val Corner = 8.dp
