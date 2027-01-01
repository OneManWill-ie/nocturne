package dev.nocturne.player.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.ui.EmptyRow
import dev.nocturne.player.ui.FastScroll
import dev.nocturne.player.ui.LocalSelection
import dev.nocturne.player.ui.ShuffleAllRow
import dev.nocturne.player.ui.StayAtTop
import dev.nocturne.player.ui.picks

@Suppress("LongParameterList") // one list, how it is ordered and what it can do
@Composable
fun TrackPage(
    tracks: List<TrackEntity>,
    currentId: String?,
    actions: LibraryActions,
    menus: Menus,
    emptyText: String,
    order: SortOrder = SortOrder(),
    /** False where the page has its own way to shuffle the lot. */
    shuffleRow: Boolean = true,
    /** What the scroll bubble says for a song; nothing where the list isn't in an order that has marks. */
    labelOf: (TrackEntity, Int) -> String? = { track, letters -> trackLabel(track, order.key, letters) },
) {
    if (tracks.isEmpty()) return EmptyPage(emptyText)
    // A new order starts at the top rather than following the row that was there.
    val state = key(order) { rememberLazyListState() }
    val selection = LocalSelection.current
    StayAtTop(state, tracks.first().id)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            if (shuffleRow) {
                item { ShuffleAllRow(tracks.size, { actions.shuffle(tracks) }) { actions.play(tracks) } }
            }
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = currentId == track.id.toString(),
                    onClick = { actions.play(tracks, index) },
                    onLongClick = {
                        menus.track(track, rest = tracks.drop(index)) {
                            selection.start(picks(tracks), track.id.toString())
                        }
                    },
                )
            }
        }
        val above = if (shuffleRow) 1 else 0
        FastScroll(state, Modifier.align(Alignment.CenterEnd)) { row, letters ->
            labelOf(tracks[(row - above).coerceIn(0, tracks.lastIndex)], letters)
        }
    }
}

/** Artists, genres, folders, playlists: tapping one opens its page. */
@Suppress("LongParameterList") // one list and what can be done with it
@Composable
fun GroupList(
    groups: List<TrackGroup>,
    kind: DetailKind,
    actions: LibraryActions,
    menus: Menus,
    emptyText: String,
    order: SortOrder = SortOrder(),
    labelOf: (TrackGroup, Int) -> String? = { group, letters -> groupLabel(group, order.key, letters = letters) },
    header: (@Composable () -> Unit)? = null,
) {
    if (groups.isEmpty() && header == null) return EmptyPage(emptyText)
    val state = key(order) { rememberLazyListState() }
    StayAtTop(state, groups.firstOrNull()?.key)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            if (header != null) item { header() }
            items(groups, key = { it.key }) { group ->
                GroupRow(
                    group = group,
                    round = kind == DetailKind.Artist || kind == DetailKind.AlbumArtist,
                    subtitle = listOfNotNull(group.detail, sortedLength(group, order)).joinToString(" · "),
                    onClick = { actions.navigator.open(kind, group.key) },
                    onLongClick = { menus.group(kind, group) },
                )
            }
            if (groups.isEmpty()) item { EmptyRow(emptyText) }
        }
        val above = if (header == null) 0 else 1
        val label = { row: Int, letters: Int ->
            groups.getOrNull((row - above).coerceAtLeast(0))?.let { labelOf(it, letters) }
        }
        FastScroll(state, Modifier.align(Alignment.CenterEnd), label)
    }
}

@Suppress("LongParameterList") // one grid, how it is ordered and marked
@Composable
fun AlbumGrid(
    albums: List<TrackGroup>,
    actions: LibraryActions,
    menus: Menus,
    order: SortOrder = SortOrder(),
    emptyText: String = "No albums",
    labelOf: (TrackGroup, Int) -> String? = { group, letters -> groupLabel(group, order.key, letters = letters) },
) {
    if (albums.isEmpty()) return EmptyPage(emptyText)
    val state = key(order) { rememberLazyGridState() }
    StayAtTop(state, albums.first().key)
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = state,
            columns = GridCells.Adaptive(TileMinWidth),
            contentPadding = PaddingValues(GridPadding),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(albums, key = { it.key }) { album ->
                AlbumTile(
                    album = album,
                    onClick = { actions.navigator.open(DetailKind.Album, album.key) },
                    onLongClick = { menus.group(DetailKind.Album, album) },
                    // The length goes first: a long artist name would push it off the end.
                    subtitle = listOfNotNull(sortedLength(album, order), album.detail).joinToString(" · "),
                )
            }
        }
        val label = { at: Int, letters: Int -> albums.getOrNull(at)?.let { labelOf(it, letters) } }
        FastScroll(state, Modifier.align(Alignment.CenterEnd), label)
    }
}

@Composable
fun EmptyPage(text: String) {
    Box(Modifier.fillMaxSize().padding(EmptyPadding), contentAlignment = Alignment.Center) {
        Text(
            text,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val TileMinWidth = 150.dp
private val GridPadding = 10.dp
private val EmptyPadding = 32.dp
