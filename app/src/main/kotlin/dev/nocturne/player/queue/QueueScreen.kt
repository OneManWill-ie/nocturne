package dev.nocturne.player.queue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.clearQueue
import dev.nocturne.playback.clearUpcoming
import dev.nocturne.playback.shuffleQueue
import dev.nocturne.player.art.Backdrop
import dev.nocturne.player.nowplaying.NowPlaying
import dev.nocturne.player.playlists.PlaylistShelf
import dev.nocturne.player.playlists.SaveQueueDialog
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.SheetState
import dev.nocturne.player.ui.sheetDrag
import dev.nocturne.player.ui.sheetScroll
import kotlinx.coroutines.launch

/** How many already-played rows stay visible above the current one on opening. */
private const val ROWS_ABOVE_CURRENT = 2

/** The queue (spec-ui §4). Drag down from the header or the top of the list, or press Back, to close. */
@Composable
fun QueueScreen(
    player: Player,
    nowPlaying: NowPlaying,
    byId: Map<String, TrackEntity>,
    sheet: SheetState,
    playlists: PlaylistShelf,
) {
    val list = rememberLazyListState()
    var saving by remember { mutableStateOf<List<TrackEntity>?>(null) }
    saving?.let { SaveQueueDialog(it, playlists) { saving = null } }
    LaunchedEffect(Unit) { list.scrollToItem((nowPlaying.index - ROWS_ABOVE_CURRENT).coerceAtLeast(0)) }
    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().sheetScroll(sheet)) {
            Row(
                modifier = Modifier.fillMaxWidth().sheetDrag(sheet).padding(horizontal = Gap, vertical = Gap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Gap),
            ) {
                IconButton(onClick = { sheet.show(false) }) { Icon(Glyphs.Down, contentDescription = "Close queue") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Queue", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${nowPlaying.index + 1} of ${nowPlaying.queueSize}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Queue-screen shuffle leaves what has already played alone.
                IconButton(onClick = { QueueUndo.undo(player, byId) }, enabled = QueueUndo.canUndo) {
                    Icon(Glyphs.Undo, contentDescription = "Undo queue change")
                }
                IconButton(onClick = { QueueUndo.redo(player, byId) }, enabled = QueueUndo.canRedo) {
                    Icon(Glyphs.Redo, contentDescription = "Redo queue change")
                }
                IconButton(onClick = {
                    QueueUndo.note(player)
                    player.shuffleQueue(wholeQueue = false) { byId[it.toString()] }
                }) {
                    Icon(Glyphs.Shuffle, contentDescription = "Shuffle upcoming")
                }
                QueueMenu(player, list) {
                    saving = (0 until player.mediaItemCount).mapNotNull { byId[player.getMediaItemAt(it).mediaId] }
                }
            }
            QueueList(player, nowPlaying, byId, list)
        }
    }
}

@Composable
private fun QueueMenu(
    player: Player,
    list: LazyListState,
    onSave: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    @Composable
    fun item(
        label: String,
        enabled: Boolean = true,
        action: () -> Unit,
    ) = DropdownMenuItem(
        text = { Text(label) },
        enabled = enabled,
        onClick = {
            open = false
            action()
        },
    )

    Box {
        IconButton(onClick = { open = true }) { Icon(Glyphs.More, contentDescription = "Queue options") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            item("Go to current track") {
                scope.launch {
                    list.animateScrollToItem((player.currentMediaItemIndex - ROWS_ABOVE_CURRENT).coerceAtLeast(0))
                }
            }
            item("Save as playlist", player.mediaItemCount > 0, onSave)
            item("Clear upcoming") {
                QueueUndo.note(player)
                player.clearUpcoming()
            }
            item("Clear queue") {
                QueueUndo.note(player)
                player.clearQueue()
            }
        }
    }
}

private val Gap = 4.dp
