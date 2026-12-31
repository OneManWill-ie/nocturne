package dev.nocturne.player

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.player.artists.ArtistLayout
import dev.nocturne.player.artists.ArtistLayoutPage
import dev.nocturne.player.artists.ArtistPage
import dev.nocturne.player.library.AlbumPage
import dev.nocturne.player.library.BrowseFolders
import dev.nocturne.player.library.FavoritesPage
import dev.nocturne.player.library.FolderPage
import dev.nocturne.player.library.HistoryPage
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState
import dev.nocturne.player.library.Menus
import dev.nocturne.player.library.PageSort
import dev.nocturne.player.library.PageSortButton
import dev.nocturne.player.library.SearchPage
import dev.nocturne.player.library.SongParts
import dev.nocturne.player.library.TabChoices
import dev.nocturne.player.library.TrackPage
import dev.nocturne.player.library.pageLabel
import dev.nocturne.player.library.pageSorted
import dev.nocturne.player.nowplaying.Titles
import dev.nocturne.player.playlists.PlaylistPage
import dev.nocturne.player.settings.AppearancePage
import dev.nocturne.player.settings.ArtistsPage
import dev.nocturne.player.settings.BackupPage
import dev.nocturne.player.settings.BandsPage
import dev.nocturne.player.settings.ButtonRowPage
import dev.nocturne.player.settings.CarStartPage
import dev.nocturne.player.settings.LastFmPage
import dev.nocturne.player.settings.LogoPage
import dev.nocturne.player.settings.LyricsPage
import dev.nocturne.player.settings.MarksPage
import dev.nocturne.player.settings.NowPlayingPage
import dev.nocturne.player.settings.PlaybackPage
import dev.nocturne.player.settings.ReplayGainPage
import dev.nocturne.player.settings.SettingsPage
import dev.nocturne.player.settings.SleepFadePage
import dev.nocturne.player.settings.SongPartsPage
import dev.nocturne.player.settings.TabsPage
import dev.nocturne.player.settings.TitlesPage
import dev.nocturne.player.settings.VersionsPage
import dev.nocturne.player.settings.WidgetsPage
import dev.nocturne.player.ui.Appearance
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalSelection
import dev.nocturne.player.ui.LocalSwipeGuard
import dev.nocturne.player.ui.SWIPE_BACK
import dev.nocturne.player.ui.SwipeGuard
import dev.nocturne.player.ui.holdSideways
import dev.nocturne.player.ui.swipeBack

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
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    // Pages of things only: on the settings ones a sideways drag may be moving a slider.
    val swipes =
        remember(destination) { preferences.getBoolean(SWIPE_BACK, false) } && destination.kind in ThingPages
    val back: () -> Unit = actions.navigator::back
    val selecting = LocalSelection.current.isActive
    // The empty pointerInput stops touches reaching the pages underneath.
    val guard = remember { SwipeGuard() }
    val swiped = Modifier.swipeBack(guard, back.takeIf { swipes && !selecting }).holdSideways()
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}.then(swiped)) {
        CompositionLocalProvider(LocalSwipeGuard provides guard) {
            when (destination.kind) {
                DetailKind.Search -> SearchPage(state, actions, menus)
                in ThingPages -> GroupPage(destination, state, actions, menus)
                else -> SettingsPageOf(destination.kind, state, actions, tabs)
            }
        }
    }
}

private val ThingPages =
    setOf(
        DetailKind.Artist,
        DetailKind.AlbumArtist,
        DetailKind.Album,
        DetailKind.Genre,
        DetailKind.Year,
        DetailKind.Decade,
        DetailKind.Folder,
        DetailKind.Playlist,
    )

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
        DetailKind.LastFm -> LastFmPage(back)
        in ArtistPages -> ArtistSettingsOf(kind, back)
        DetailKind.Widgets -> WidgetsPage(back)
        DetailKind.Appearance -> AppearancePage(back)
        DetailKind.Backup -> BackupPage(state.musicRoot, back)
        DetailKind.Opening -> LandingPage(back)
        DetailKind.AlbumVersions -> VersionsPage(back)
        in PlayerPages -> PlayerPageOf(kind, back)
        else -> SettingsPage(state, actions)
    }
}

private val ArtistPages =
    setOf(DetailKind.Artists, DetailKind.ArtistLayout, DetailKind.BandMembers, DetailKind.Logos)

/** The settings that are about artists. */
@Composable
private fun ArtistSettingsOf(
    kind: DetailKind,
    back: () -> Unit,
) {
    when (kind) {
        DetailKind.Artists -> ArtistsPage(back)
        DetailKind.ArtistLayout -> ArtistLayoutPage(back)
        DetailKind.BandMembers -> BandsPage(back)
        else -> LogoPage(back)
    }
}

private val PlayerPages =
    setOf(
        DetailKind.ReplayGain,
        DetailKind.Lyrics,
        DetailKind.NowPlayingButtons,
        DetailKind.ButtonRow,
        DetailKind.SleepFade,
        DetailKind.Playback,
        DetailKind.CarStart,
        DetailKind.SongParts,
        DetailKind.Titles,
        DetailKind.Marks,
        DetailKind.History,
    )

/** The settings that are about playing songs. */
@Composable
private fun PlayerPageOf(
    kind: DetailKind,
    back: () -> Unit,
) {
    when (kind) {
        DetailKind.ReplayGain -> ReplayGainPage(back)
        DetailKind.Lyrics -> LyricsPage(back)
        DetailKind.NowPlayingButtons -> NowPlayingPage(back)
        DetailKind.ButtonRow -> ButtonRowPage(back)
        DetailKind.SleepFade -> SleepFadePage(back)
        DetailKind.Playback -> PlaybackPage(back)
        DetailKind.CarStart -> CarStartPage(back)
        DetailKind.SongParts -> SongPartsPage(back)
        DetailKind.Titles -> TitlesPage(back)
        DetailKind.Marks -> MarksPage(back)
        else -> HistoryPage(back)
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
        DetailKind.Album -> AlbumPage(group, state, actions, menus)
        DetailKind.Playlist ->
            if (group.lines != null) {
                PlaylistPage(group, state, actions, menus)
            } else {
                SongsPage(destination.kind, group, state.currentId, actions, menus)
            }
        DetailKind.Folder ->
            if (BrowseFolders.levels) {
                FolderPage(group, state, actions, menus)
            } else {
                SongsPage(destination.kind, group, state.currentId, actions, menus)
            }
        else -> SongsPage(destination.kind, group, state.currentId, actions, menus)
    }
}

/** The songs of a year, genre, folder or made-up list, in an order of the user's choosing. */
@Composable
private fun SongsPage(
    kind: DetailKind,
    group: TrackGroup,
    currentId: String?,
    actions: LibraryActions,
    menus: Menus,
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    // One order for all pages of a kind: whoever sorts one decade by artist wants the rest so.
    val name = "page_sort_${kind.name}"
    var sort by remember(kind) { mutableStateOf(PageSort.load(preferences.getString(name, null))) }
    val tracks = remember(group.tracks, sort) { pageSorted(group.tracks, sort) }
    Column(Modifier.fillMaxSize()) {
        BackRow(actions.navigator::back, group.name, group.detail) {
            PageSortButton(kind, sort) {
                sort = it
                preferences.edit().putString(name, it.save()).apply()
            }
            IconButton(onClick = { actions.addToQueue(tracks) }) {
                Icon(Glyphs.QueueAdd, contentDescription = "Add to queue")
            }
            IconButton(onClick = { actions.play(tracks) }) {
                Icon(Glyphs.Play, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
            }
        }
        // A new order starts at the top.
        key(sort) {
            TrackPage(tracks, currentId, actions, menus, "No songs") { track, letters ->
                pageLabel(kind, sort, track, letters)
            }
        }
    }
}
