@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.nocturne.player.queue

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.moveInQueue
import dev.nocturne.player.art.AlbumArt
import dev.nocturne.player.library.MarkedTitle
import dev.nocturne.player.library.PickedMark
import dev.nocturne.player.library.TrackLength
import dev.nocturne.player.nowplaying.NowPlaying
import dev.nocturne.player.nowplaying.Progress
import dev.nocturne.player.nowplaying.displayArtist
import dev.nocturne.player.nowplaying.rememberBarProgress
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.GripRoom
import dev.nocturne.player.ui.GrippedColumn
import dev.nocturne.player.ui.LocalAppearance
import dev.nocturne.player.ui.Reorder
import dev.nocturne.player.ui.indexAfterMove
import dev.nocturne.player.ui.picked
import dev.nocturne.player.ui.refuseRightSwipes
import dev.nocturne.player.ui.rememberReorder
import dev.nocturne.player.ui.slidingRow

/** [title] is what the player calls it, for a song that has since left the library. */
private class QueueRow(val key: String, val track: TrackEntity?, val title: String?)

private const val PLAYED_ALPHA = 0.5f
private const val DISMISS_AT = 0.4f
private const val CURRENT_ALPHA = 0.7f
private const val WASH_ALPHA = 0.08f

/** Swipe left removes a row; the handle drags it elsewhere; tap jumps to it. */
@Composable
fun QueueList(
    player: Player,
    nowPlaying: NowPlaying,
    byId: Map<String, TrackEntity>,
    list: LazyListState,
) {
    val rows = rememberRows(player, nowPlaying.queueVersion, byId)
    val swap = remember(rows) { { from: Int, to: Int -> rows.add(to, rows.removeAt(from)) } }
    val drop =
        remember(player) {
            { from: Int, to: Int ->
                QueueUndo.note(player)
                player.moveInQueue(from, to)
            }
        }
    val reorder = rememberReorder(list, swap, drop)
    val lifted = MaterialTheme.colorScheme.surfaceContainerHigh
    val appearance = LocalAppearance.current
    val playing = PlayingLook(player, nowPlaying.isPlaying, appearance)
    // The player's list only changes on the drop; until then its current song moves with the rows.
    val current = reorder.index?.let { indexAfterMove(nowPlaying.index, reorder.origin, it) } ?: nowPlaying.index

    Box(Modifier.fillMaxSize()) {
        GrippedColumn(Modifier.fillMaxSize(), list, PaddingValues(end = GripRoom)) {
            itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                val dragging = reorder.index == index
                val placement =
                    if (dragging) {
                        Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offset }.background(lifted)
                    } else {
                        slidingRow()
                    }
                Box(modifier = placement) {
                    val remove = {
                        QueueUndo.note(player)
                        player.removeMediaItem(rows.indexOf(row))
                    }
                    SwipeToRemove(nowPlaying.queueVersion, onRemove = remove) {
                        SongRow(
                            track = row.track,
                            missing = row.title ?: "Missing track",
                            isCurrent = index == current,
                            isPlayed = index < current,
                            playing = playing,
                            handle = Modifier.reorderHandle(row.key, index, reorder),
                            onClick = {
                                player.seekToDefaultPosition(rows.indexOf(row))
                                player.play()
                            },
                        )
                    }
                }
            }
        }
        // Not while a row is carried: the edges are where it is taken to scroll.
        val row = rows.getOrNull(current).takeIf { appearance.queuePin && reorder.index == null }
        if (row != null) PinnedSong(list, current, row.track, row.title, playing)
    }
}

/** The queue as rows that can be moved about, read again when its [version] changes. */
@Composable
private fun rememberRows(
    player: Player,
    version: Int,
    byId: Map<String, TrackEntity>,
) = remember(version, byId) {
    val items = (0 until player.mediaItemCount).map(player::getMediaItemAt)
    queueKeys(items.map { it.mediaId })
        .mapIndexed { i, key ->
            val item = items[i]
            QueueRow(key, byId[item.mediaId], item.mediaMetadata.title?.toString())
        }
        .toMutableStateList()
}

@Composable
internal fun Modifier.reorderHandle(
    key: String,
    index: Int,
    reorder: Reorder,
): Modifier {
    val current by rememberUpdatedState(index)
    return pointerInput(key, reorder) {
        detectDragGestures(
            onDragStart = { reorder.start(current) },
            onDragEnd = reorder::end,
            onDragCancel = reorder::end,
        ) { change, amount ->
            change.consume()
            reorder.drag(amount.y)
        }
    }
}

@Composable
internal fun SwipeToRemove(
    queueVersion: Int,
    onRemove: () -> Unit,
    content: @Composable () -> Unit,
) {
    val remove by rememberUpdatedState(onRemove)
    val density = LocalDensity.current
    // Not saveable, and reset with the queue: a stale "dismissed" state would remove a second row.
    val state =
        remember(queueVersion) {
            SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, density) { it * DISMISS_AT }
        }
    LaunchedEffect(state.currentValue) {
        if (state.currentValue == SwipeToDismissBoxValue.EndToStart) remove()
    }
    // Rows are see-through at rest, so they need a ground of their own while moving aside.
    val swiping by remember(state) { derivedStateOf { state.dismissDirection != SwipeToDismissBoxValue.Settled } }
    val ground = if (swiping) MaterialTheme.colorScheme.surface else Color.Transparent
    SwipeToDismissBox(
        modifier = Modifier.refuseRightSwipes(),
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            if (swiping) {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Text("Remove", modifier = Modifier.padding(horizontal = Edge))
                }
            }
        },
    ) {
        // Swiped left and flicked back, the row's spring would carry it past its place.
        val inPlace =
            Modifier.graphicsLayer {
                val offset = runCatching { state.requireOffset() }.getOrDefault(0f)
                translationX = -offset.coerceAtLeast(0f)
            }
        Box(inPlace.background(ground)) { content() }
    }
}

/** A row of a list that can be rearranged: the queue, or a playlist. */
@OptIn(ExperimentalFoundationApi::class)
@Suppress("LongParameterList") // one row's state plus its gestures
@Composable
internal fun SongRow(
    track: TrackEntity?,
    isCurrent: Boolean,
    isPlayed: Boolean,
    handle: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    missing: String = "Missing track",
    selected: Boolean = false,
    canMove: Boolean = true,
    /** What the thing at the row's end looks like, and is called. */
    icon: ImageVector = Glyphs.Handle,
    iconSays: String = "Reorder",
    /** Extra marks for the current row; the queue's. */
    playing: PlayingLook? = null,
) {
    val look = playing?.takeIf { isCurrent }
    val progress = look?.takeIf { it.fill }?.let { rememberBarProgress(it.player) }
    val wash = MaterialTheme.colorScheme.onSurface.copy(alpha = WASH_ALPHA)
    val line = MaterialTheme.colorScheme.primary
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    if (isCurrent) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = CURRENT_ALPHA)
                    } else {
                        Color.Transparent
                    },
                )
                .then(if (progress == null) Modifier else Modifier.playedSoFar(progress, wash, line, look.fillDown))
                .picked(selected)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = Edge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap),
    ) {
        RowCover(track, look, isPlayed, selected)
        Column(modifier = Modifier.weight(1f).padding(vertical = Gap).alpha(if (isPlayed) PLAYED_ALPHA else 1f)) {
            MarkedTitle(track?.path, track?.title.orEmpty()) {
                Text(
                    text = track?.title ?: missing,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = it,
                )
            }
            Text(
                text = if (track == null) "Not in the library" else displayArtist(track.artist),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RowLength(track?.durationMs, progress, isPlayed)
        // Keeps its space when hidden, so the row doesn't change shape.
        Box(modifier = (if (canMove) handle else Modifier).size(HandleTarget), contentAlignment = Alignment.Center) {
            if (canMove) {
                Icon(icon, contentDescription = iconSays, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RowCover(
    track: TrackEntity?,
    look: PlayingLook?,
    isPlayed: Boolean,
    selected: Boolean,
) {
    Box(Modifier.size(Thumbnail)) {
        AlbumArt(
            path = track?.path,
            sizePx = with(LocalDensity.current) { Thumbnail.roundToPx() },
            corner = Corner,
            modifier = Modifier.size(Thumbnail).alpha(if (isPlayed) PLAYED_ALPHA else 1f),
        )
        if (look?.bars == true) PlayingBars(look.moving, Corner, Modifier.size(Thumbnail))
        if (selected) PickedMark(Modifier.size(Thumbnail), Corner)
    }
}

/** The length, with the time gone by in front of it on a row that shows how far it is. */
@Composable
private fun RowLength(
    lengthMs: Long?,
    progress: State<Progress>?,
    isPlayed: Boolean,
) {
    if (progress != null && lengthMs != null) {
        PlayedOfLength(progress, lengthMs)
    } else {
        TrackLength(lengthMs, Modifier.alpha(if (isPlayed) PLAYED_ALPHA else 1f))
    }
}

private val Edge = 16.dp
private val Gap = 10.dp
private val Thumbnail = 44.dp
private val Corner = 6.dp
private val HandleTarget = 56.dp
