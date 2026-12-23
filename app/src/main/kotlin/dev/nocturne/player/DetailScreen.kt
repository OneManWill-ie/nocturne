package dev.nocturne.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import dev.nocturne.library.browse.TrackGroup

/** The page of one artist, album, genre, folder or playlist. */
@Composable
fun DetailScreen(
    destination: Destination,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    // The empty pointerInput stops touches reaching the pages underneath.
    val page = Modifier.fillMaxSize().pointerInput(Unit) {}
    if (destination.kind == DetailKind.Search) {
        Box(page) { SearchPage(state, actions, menus) }
        return
    }
    val group = state.group(destination)
    if (group == null) {
        // Gone in a rescan or an outside edit; unless the playlists just aren't read yet.
        if (destination.kind != DetailKind.Playlist || state.playlists != null) {
            LaunchedEffect(destination) { actions.navigator.back() }
        }
        return
    }
    Box(page) {
        when (destination.kind) {
            DetailKind.Artist -> ArtistPage(group, state, actions, menus)
            DetailKind.Album -> AlbumPage(group, state.currentId, actions, menus)
            DetailKind.Playlist ->
                if (group.lines != null) {
                    PlaylistPage(group, state, actions, menus)
                } else {
                    SongsPage(group, state.currentId, actions, menus)
                }
            DetailKind.Genre, DetailKind.Folder -> SongsPage(group, state.currentId, actions, menus)
            DetailKind.Search -> Unit
        }
    }
}

@Composable
private fun SongsPage(
    group: TrackGroup,
    currentId: String?,
    actions: LibraryActions,
    menus: Menus,
) {
    Column(Modifier.fillMaxSize()) {
        BackRow(actions.navigator::back, group.name, group.detail) {
            IconButton(onClick = { actions.play(group.tracks) }) {
                Icon(Glyphs.Play, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
            }
        }
        TrackPage(group.tracks, currentId, actions, menus, "No songs")
    }
}
