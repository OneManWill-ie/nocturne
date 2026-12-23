package dev.nocturne.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity

@Composable
fun TrackPage(
    tracks: List<TrackEntity>,
    currentId: String?,
    actions: LibraryActions,
    menus: MenuTargets,
    emptyText: String,
) {
    if (tracks.isEmpty()) return EmptyPage(emptyText)
    val state = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = currentId == track.id.toString(),
                    onClick = { actions.play(tracks, index) },
                    onLongClick = { menus.track(track) },
                )
            }
        }
        FastScroll(state, tracks.size, { sectionLetter(tracks[it].title) }, Modifier.align(Alignment.CenterEnd))
    }
}

/** Artists, genres, folders, playlists: tapping one plays all of it. */
@Composable
fun GroupList(
    groups: List<TrackGroup>,
    round: Boolean,
    actions: LibraryActions,
    menus: MenuTargets,
    emptyText: String,
) {
    if (groups.isEmpty()) return EmptyPage(emptyText)
    val state = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            items(groups, key = { it.key }) { group ->
                GroupRow(
                    group = group,
                    round = round,
                    onClick = { actions.play(group.tracks) },
                    onLongClick = { menus.group(group) },
                )
            }
        }
        FastScroll(state, groups.size, { sectionLetter(groups[it].name) }, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
fun AlbumGrid(
    albums: List<TrackGroup>,
    actions: LibraryActions,
    menus: MenuTargets,
) {
    if (albums.isEmpty()) return EmptyPage("No albums")
    LazyVerticalGrid(
        columns = GridCells.Adaptive(TileMinWidth),
        contentPadding = PaddingValues(GridPadding),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(albums, key = { it.key }) { album ->
            AlbumTile(
                album = album,
                onClick = { actions.play(album.tracks) },
                onLongClick = { menus.group(album) },
            )
        }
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
