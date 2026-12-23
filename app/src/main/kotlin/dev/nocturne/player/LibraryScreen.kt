package dev.nocturne.player

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
    modifier: Modifier,
) {
    val pager = rememberRememberedPager()
    val pages = rememberSaveableStateHolder()
    val stack = actions.navigator.stack
    val open = stack.lastOrNull()
    // The files are live: read them again each time they're about to be shown.
    val showingPlaylists = LibraryPage.entries[pager.settledPage] == LibraryPage.Playlists
    LaunchedEffect(showingPlaylists, open?.kind == DetailKind.Playlist, state.catalog.tracks) {
        if (showingPlaylists || open?.kind == DetailKind.Playlist) actions.playlists.reload()
    }

    Box(modifier.fillMaxSize().safeDrawingPadding()) {
        // Not drawn under an open page, which has no background of its own to hide it.
        Column(Modifier.drawWithContent { if (open == null) drawContent() }) {
            if (state.catalog.tracks.isEmpty()) {
                EmptyLibrary(state, actions, Modifier.weight(1f))
            } else {
                LibraryHeader(state, actions)
                LibraryPages(pager, state, actions, menus, Modifier.weight(1f))
            }
        }
        if (open != null) {
            // Keeps each page's scroll while others are opened on top of it.
            pages.SaveableStateProvider("${stack.size}:${open.kind}:${open.key}") {
                DetailScreen(open, state, actions, menus)
            }
        }
    }
    BackHandler(enabled = open != null) { actions.navigator.back() }
}

@Composable
private fun LibraryPages(
    pager: PagerState,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
    modifier: Modifier,
) {
    Column(modifier) {
        PageTabs(pager)
        // The neighbours are composed ahead, so a swipe doesn't have to build a page as it moves.
        HorizontalPager(state = pager, modifier = Modifier.weight(1f), beyondViewportPageCount = 1) { index ->
            PageContent(LibraryPage.entries[index], state, actions, menus)
        }
    }
}

@Composable
private fun PageContent(
    page: LibraryPage,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    val catalog = state.catalog
    when (page) {
        LibraryPage.Favorites -> TrackPage(catalog.favorites, state.currentId, actions, menus, NO_FAVORITES)
        LibraryPage.Tracks -> TrackPage(catalog.tracks, state.currentId, actions, menus, "No songs")
        LibraryPage.Albums -> AlbumGrid(catalog.albums, actions, menus)
        LibraryPage.Recent -> AlbumGrid(catalog.recentAlbums, actions, menus)
        LibraryPage.Playlists -> PlaylistList(state, actions, menus)
        LibraryPage.Artists -> GroupList(catalog.artists, DetailKind.Artist, actions, menus, "No artists")
        LibraryPage.Genres -> GroupList(catalog.genres, DetailKind.Genre, actions, menus, "No genres")
        LibraryPage.Folders -> GroupList(catalog.folders, DetailKind.Folder, actions, menus, "No folders")
    }
}

@Composable
private fun PlaylistList(
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    var naming by remember { mutableStateOf(false) }
    val empty = if (state.playlists == null) "Reading playlists..." else NO_PLAYLISTS
    GroupList(state.allPlaylists, DetailKind.Playlist, actions, menus, empty) {
        ActionRow(Glyphs.Plus, "New playlist") { naming = true }
    }
    if (naming) {
        NewPlaylistDialog(onCreate = { actions.playlists.create(it, emptyList()) }, onDismiss = { naming = false })
    }
}

/** Comes back on the page last looked at; Tracks the first time. */
@Composable
private fun rememberRememberedPager(): PagerState {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    val initial = rememberSaveable { preferences.getInt(PAGE_KEY, LibraryPage.Tracks.ordinal) }
    val pager = rememberPagerState(initial.coerceIn(LibraryPage.entries.indices)) { LibraryPage.entries.size }
    LaunchedEffect(pager.settledPage) {
        preferences.edit().putInt(PAGE_KEY, pager.settledPage).apply()
    }
    return pager
}

@Composable
private fun PageTabs(pager: PagerState) {
    val scope = rememberCoroutineScope()
    ScrollableTabRow(
        selectedTabIndex = pager.currentPage,
        containerColor = Color.Transparent,
        edgePadding = TabEdge,
        divider = {},
    ) {
        LibraryPage.entries.forEach { page ->
            Tab(
                selected = pager.currentPage == page.ordinal,
                onClick = { scope.launch { pager.animateScrollToPage(page.ordinal) } },
                selectedContentColor = MaterialTheme.colorScheme.onBackground,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = IDLE_TAB_ALPHA),
                text = { Text(page.title.uppercase(), style = MaterialTheme.typography.titleSmall) },
            )
        }
    }
}

@Composable
private fun LibraryHeader(
    state: LibraryState,
    actions: LibraryActions,
) {
    val isScanning = state.isScanning
    var menuOpen by remember { mutableStateOf(false) }
    var replayGainOpen by remember { mutableStateOf(false) }
    if (replayGainOpen) ReplayGainDialog(onDismiss = { replayGainOpen = false })
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = ScreenPadding, end = TabEdge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Library", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        if (isScanning) CircularProgressIndicator()
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Glyphs.More, contentDescription = "Library menu")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("ReplayGain") },
                    onClick = {
                        menuOpen = false
                        replayGainOpen = true
                    },
                )
                DropdownMenuItem(
                    text = { Text("Music folder: ${state.musicRoot.substringAfterLast('/')}") },
                    enabled = !isScanning,
                    onClick = {
                        menuOpen = false
                        actions.chooseFolder()
                    },
                )
                DropdownMenuItem(
                    text = { Text(if (isScanning) "Scanning..." else "Rescan library") },
                    enabled = !isScanning,
                    onClick = {
                        menuOpen = false
                        actions.rescan()
                    },
                )
            }
        }
    }
}

@Composable
private fun EmptyLibrary(
    state: LibraryState,
    actions: LibraryActions,
    modifier: Modifier,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ScreenPadding),
        ) {
            if (state.isScanning) {
                CircularProgressIndicator()
                Text(text = "Scanning...", style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(text = "No music found", style = MaterialTheme.typography.bodyLarge)
                Button(onClick = actions.rescan) { Text("Scan ${state.musicRoot.substringAfterLast('/')}") }
                TextButton(onClick = actions.chooseFolder) { Text("Choose folder") }
            }
        }
    }
}

private const val PAGE_KEY = "page"
private const val IDLE_TAB_ALPHA = 0.6f
private const val NO_FAVORITES = "No favorites yet. Long-press a song, or tap the heart while it plays."
private const val NO_PLAYLISTS = "No .m3u or .m3u8 files found in the Music folder."
private val ScreenPadding = 16.dp
private val TabEdge = 4.dp
