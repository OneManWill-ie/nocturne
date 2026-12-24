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

/** Whatever is open over the library: a page of one thing, search or settings. */
@Suppress("LongParameterList") // everything any of those pages needs
@Composable
fun DetailScreen(
    destination: Destination,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
    tabs: TabChoices,
) {
    // The empty pointerInput stops touches reaching the pages underneath.
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
        when (destination.kind) {
            DetailKind.Search -> SearchPage(state, actions, menus)
            DetailKind.Artist, DetailKind.AlbumArtist, DetailKind.Album -> GroupPage(destination, state, actions, menus)
            DetailKind.Genre, DetailKind.Folder, DetailKind.Playlist -> GroupPage(destination, state, actions, menus)
            else -> SettingsPageOf(destination.kind, state, actions, tabs)
        }
    }
}

/** The list of settings, or the page of one of them. */
@Composable
private fun SettingsPageOf(
    kind: DetailKind,
    state: LibraryState,
    actions: LibraryActions,
    tabs: TabChoices,
) {
    val back = actions.navigator::back
    when (kind) {
        DetailKind.Tabs -> TabsPage(tabs, back)
        DetailKind.Favorites -> FavoritesPage(state, actions)
        DetailKind.ReplayGain -> ReplayGainPage(back)
        DetailKind.Lyrics -> LyricsPage(back)
        DetailKind.LastFm -> LastFmPage(back)
        DetailKind.Artists -> ArtistsPage(back)
        DetailKind.ArtistLayout -> ArtistLayoutPage(back)
        DetailKind.Widgets -> WidgetsPage(back)
        DetailKind.NowPlayingButtons -> NowPlayingPage(back)
        DetailKind.Appearance -> AppearancePage(back)
        DetailKind.History -> HistoryPage(back)
        else -> SettingsPage(state, actions)
    }
}

/** The page of one artist, album, genre, folder or playlist. */
@Composable
private fun GroupPage(
    destination: Destination,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    val group = state.group(destination)
    if (group == null) {
        // Gone in a rescan or an outside edit; unless the playlists just aren't read yet.
        if (destination.kind != DetailKind.Playlist || state.playlists != null) {
            LaunchedEffect(destination) { actions.navigator.back() }
        }
        return
    }
    when (destination.kind) {
        DetailKind.Artist, DetailKind.AlbumArtist -> ArtistPage(group, state, actions, menus)
        DetailKind.Album -> AlbumPage(group, state.currentId, actions, menus)
        DetailKind.Playlist ->
            if (group.lines != null) {
                PlaylistPage(group, state, actions, menus)
            } else {
                SongsPage(group, state.currentId, actions, menus)
            }
        else -> SongsPage(group, state.currentId, actions, menus)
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
            IconButton(onClick = { actions.addToQueue(group.tracks) }) {
                Icon(Glyphs.QueueAdd, contentDescription = "Add to queue")
            }
            IconButton(onClick = { actions.play(group.tracks) }) {
                Icon(Glyphs.Play, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
            }
        }
        TrackPage(group.tracks, currentId, actions, menus, "No songs")
    }
}
