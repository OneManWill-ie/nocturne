@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.nocturne.player.playlists

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.count
import dev.nocturne.library.playlist.PathStyle
import dev.nocturne.library.playlist.PlaylistChange
import dev.nocturne.library.playlist.PlaylistLine
import dev.nocturne.player.Navigator
import dev.nocturne.player.files.FileAccess
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState
import dev.nocturne.player.library.Menus
import dev.nocturne.player.queue.SongRow
import dev.nocturne.player.queue.SwipeToRemove
import dev.nocturne.player.queue.queueKeys
import dev.nocturne.player.queue.reorderHandle
import dev.nocturne.player.ui.ActionRow
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.EmptyRow
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.GripRoom
import dev.nocturne.player.ui.GrippedColumn
import dev.nocturne.player.ui.LocalSelection
import dev.nocturne.player.ui.Pick
import dev.nocturne.player.ui.RowTaps
import dev.nocturne.player.ui.rememberReorder
import dev.nocturne.player.ui.rowTaps
import dev.nocturne.player.ui.slidingRow
import kotlinx.coroutines.launch

private class Line(val key: String, val line: PlaylistLine)

/** Whether songs can be swiped off a playlist. Off unless asked for: it is easy to do by accident. */
const val SWIPE_REMOVE = "swipe_remove"

/** A playlist file: rearranging it here rewrites the file. */
@Composable
fun PlaylistPage(
    playlist: TrackGroup,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    var picking by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val shelf = actions.playlists
    val current by rememberUpdatedState(playlist)
    val remove: (PlaylistChange, String) -> Unit = { change, name ->
        shelf.change(current, change) { edit ->
            scope.launch { snackbar.offer("Removed $name") { shelf.undo(edit) } }
        }
    }
    val repath: (PathStyle) -> Unit = { style -> scope.convertPaths(shelf, current, style, snackbar) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BackRow(actions.navigator::back, playlist.name, playlist.detail) {
                IconButton(onClick = { actions.addToQueue(playlist.tracks) }) {
                    Icon(Glyphs.QueueAdd, contentDescription = "Add to queue")
                }
                IconButton(onClick = { actions.shuffle(playlist.tracks) }) {
                    Icon(Glyphs.Shuffle, contentDescription = "Shuffle")
                }
                IconButton(onClick = { actions.play(playlist.tracks) }) {
                    Icon(Glyphs.Play, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
                }
                PlaylistMenu(playlist, actions, repath) { viewing = true }
            }
            ActionRow(Glyphs.Plus, "Add songs") { picking = true }
            PlaylistLines(playlist, state.currentId, actions, menus, remove)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        if (viewing) PlaylistFileText(current) { viewing = false }
        if (picking) {
            SongPicker(state.catalog.tracks, onPick = { shelf.add(current, it) }, onDismiss = { picking = false })
        }
    }
}

@Composable
private fun PlaylistLines(
    playlist: TrackGroup,
    currentId: String?,
    actions: LibraryActions,
    menus: Menus,
    onRemove: (change: PlaylistChange, name: String) -> Unit,
) {
    val shelf = actions.playlists
    val selection = LocalSelection.current
    val lines = playlist.lines.orEmpty()
    if (lines.isEmpty()) return EmptyRow("No songs in this playlist yet.")
    val rows =
        remember(lines, shelf.revision) {
            queueKeys(lines.map { it.path }).mapIndexed { i, key -> Line(key, lines[i]) }.toMutableStateList()
        }
    val list = rememberLazyListState()
    ScrollToFocus(actions.navigator, playlist.key, list)
    val current by rememberUpdatedState(playlist)
    val swap = remember(rows) { { from: Int, to: Int -> rows.add(to, rows.removeAt(from)) } }
    val drop =
        remember(shelf) { { from: Int, to: Int -> shelf.change(current, PlaylistChange.Move(from, to)) } }
    val reorder = rememberReorder(list, swap, drop)
    val lifted = MaterialTheme.colorScheme.surfaceContainerHigh
    val removePicked: (Set<String>) -> Unit = { keys ->
        val places = rows.indices.filter { rows[it].key in keys }.toSet()
        onRemove(PlaylistChange.RemoveSeveral(places), count(places.size, "song"))
    }
    val startPicking: (String) -> Unit = { key ->
        selection.start(rows.mapNotNull { row -> row.line.track?.let { Pick(row.key, it) } }, key, removePicked)
    }

    val swipes = rememberSwipeRemove()
    val askAbout = missingSongAsker(rows, onRemove)

    GrippedColumn(Modifier.fillMaxSize(), list, PaddingValues(end = GripRoom)) {
        itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
            val placement =
                if (reorder.index == index) {
                    Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offset }.background(lifted)
                } else {
                    slidingRow()
                }
            val track = row.line.track
            val remove = { onRemove(PlaylistChange.Remove(rows.indexOf(row)), name(row.line)) }
            val taps =
                rowTaps(
                    row.key,
                    onClick = {
                        // Its place among the lines that have a song behind them.
                        val at = rows.take(rows.indexOf(row)).count { it.line.track != null }
                        if (track != null) actions.play(playlist.tracks, at) else askAbout(row)
                    },
                    onLongClick = {
                        if (track != null) {
                            val below = rows.drop(rows.indexOf(row)).mapNotNull { it.line.track }
                            menus.track(track, remove, below) { startPicking(row.key) }
                        } else {
                            askAbout(row)
                        }
                    },
                )
            Box(placement) {
                val handle = Modifier.reorderHandle(row.key, index, reorder)
                PlaylistRow(row.line, taps, currentId, handle, shelf, remove.takeIf { swipes })
            }
        }
    }
}

/** Brings the asked-for line into view, with a couple above it to show where it sits. */
@Composable
private fun ScrollToFocus(
    navigator: Navigator,
    key: String,
    list: LazyListState,
) {
    val focus = navigator.focus?.takeIf { it.key == key } ?: return
    LaunchedEffect(focus) {
        list.scrollToItem((focus.line - LINES_ABOVE).coerceAtLeast(0))
        navigator.focus = null
    }
}

private const val LINES_ABOVE = 2

@Suppress("LongParameterList") // one line of the file and its gestures
@Composable
private fun PlaylistRow(
    line: PlaylistLine,
    taps: RowTaps,
    currentId: String?,
    handle: Modifier,
    shelf: PlaylistShelf,
    /** Null when songs can't be swiped away. */
    onSwipeAway: (() -> Unit)?,
) {
    val track = line.track
    val content: @Composable () -> Unit = {
        SongRow(
            track = track,
            isCurrent = track != null && currentId == track.id.toString(),
            isPlayed = false,
            handle = handle,
            // A missing entry has no song to pick.
            onClick = if (track == null && taps.picking) ({}) else taps.onClick,
            onLongClick = taps.onLongClick,
            missing = line.path.substringAfterLast('/'),
            selected = taps.selected,
            canMove = !taps.picking,
        )
    }
    // While picking, a sideways slip must not remove anything.
    if (taps.picking || onSwipeAway == null) {
        content()
    } else {
        SwipeToRemove(shelf.revision, onRemove = onSwipeAway, content)
    }
}

@Composable
private fun rememberSwipeRemove(): Boolean {
    val context = LocalContext.current
    return remember { context.getSharedPreferences("library", Context.MODE_PRIVATE).getBoolean(SWIPE_REMOVE, false) }
}

/** Asks about a line with no song behind it: call what this returns with that line. */
@Composable
private fun missingSongAsker(
    rows: List<Line>,
    onRemove: (change: PlaylistChange, name: String) -> Unit,
): (Line) -> Unit {
    var lost by remember { mutableStateOf<Line?>(null) }
    lost?.let { row ->
        MissingSong(row.line.path, { onRemove(PlaylistChange.Remove(rows.indexOf(row)), name(row.line)) }) {
            lost = null
        }
    }
    return { lost = it }
}

private fun name(line: PlaylistLine): String = line.track?.title ?: line.path.substringAfterLast('/')

/** A line with no song behind it: what it says, and the way to drop it. */
@Composable
private fun MissingSong(
    path: String,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Song not found") },
        text = { Text(missingText(path, FileAccess.canWrite(context))) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = {
            TextButton(
                onClick = {
                    onRemove()
                    onDismiss()
                },
            ) { Text("Remove from playlist") }
        },
    )
}

/** The line as the file has it, and why it may not be seen when there is a likely reason. */
fun missingText(
    path: String,
    allFiles: Boolean,
): String {
    val hidden = path.split('/', '\\').any { it.startsWith('.') && it != "." && it != ".." }
    if (!hidden || allFiles) return path
    return "$path\n\nNames starting with a dot are hidden from Nocturne unless it has \"All files access\"."
}
