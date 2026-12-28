package dev.nocturne.player.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.GripRoom
import kotlinx.coroutines.launch

/** How many rows are left above the playing song when the queue goes to it. */
private const val ROWS_ABOVE_CURRENT = 2

/** Brings the queue's row [current] back, a little way down from the top. */
internal suspend fun LazyListState.showSong(current: Int) = animateScrollToItem(rowToShow(current))

/** Where the queue opens, with the playing song [current] in the same place. */
internal suspend fun LazyListState.openAtSong(current: Int) = scrollToItem(rowToShow(current))

private fun rowToShow(current: Int) = (current - ROWS_ABOVE_CURRENT).coerceAtLeast(0)

/** Which way the playing song's row has gone out of sight. */
internal enum class Gone { Above, Below }

/** A row on screen: which it is, and where its top and bottom are. */
internal class RowSpan(
    val index: Int,
    val top: Int,
    val bottom: Int,
)

/**
 * Where row [current] has gone, given the [rows] laid out and the part of the
 * list that can be seen; null while all of it shows. The pinned copy takes over
 * as soon as the row crosses an edge, so it seems to stick there.
 */
internal fun goneFrom(
    current: Int,
    rows: List<RowSpan>,
    seen: IntRange,
): Gone? {
    if (rows.isEmpty()) return null
    val row = rows.firstOrNull { it.index == current }
    return when {
        row == null -> if (current < rows.first().index) Gone.Above else Gone.Below
        row.top < seen.first -> Gone.Above
        row.bottom > seen.last -> Gone.Below
        else -> null
    }
}

private fun LazyListState.whereIs(current: Int): Gone? {
    val layout = layoutInfo
    val rows = layout.visibleItemsInfo.map { RowSpan(it.index, it.offset, it.offset + it.size) }
    return goneFrom(current, rows, layout.viewportStartOffset..layout.viewportEndOffset)
}

/**
 * The playing song's row, held at whichever edge of the queue it has scrolled
 * past; tapping it goes back to the song. Nothing while the row itself shows.
 */
@Composable
internal fun BoxScope.PinnedSong(
    list: LazyListState,
    current: Int,
    track: TrackEntity?,
    title: String?,
    playing: PlayingLook,
) {
    val gone by remember(list, current) { derivedStateOf { list.whereIs(current) } }
    // Held from before the row can leave: the scroll back has to outlast it.
    val scope = rememberCoroutineScope()
    val way = gone ?: return
    val above = way == Gone.Above
    val edge = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .align(if (above) Alignment.TopCenter else Alignment.BottomCenter)
            // In line with the rows, leaving the scroll grip to be caught.
            .padding(end = GripRoom)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (!above) HorizontalDivider(color = edge)
        SongRow(
            track = track,
            missing = title ?: "Missing track",
            isCurrent = true,
            isPlayed = false,
            playing = playing,
            handle = Modifier,
            icon = if (above) Glyphs.Up else Glyphs.Down,
            iconSays = "Go to the playing song",
            onClick = { scope.launch { list.showSong(current) } },
        )
        if (above) HorizontalDivider(color = edge)
    }
}
