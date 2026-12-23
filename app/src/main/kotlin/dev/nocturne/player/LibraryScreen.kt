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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.playlist.loadPlaylists
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Paths

/** A container opened with "View songs", held by key so it follows rescans. */
private data class Opened(val page: LibraryPage, val key: String)

@Composable
fun LibraryScreen(
    state: LibraryState,
    actions: LibraryActions,
    modifier: Modifier,
) {
    Column(modifier = modifier.fillMaxSize().safeDrawingPadding()) {
        if (state.catalog.tracks.isEmpty()) {
            EmptyLibrary(state.isScanning, actions.rescan, Modifier.weight(1f))
        } else {
            LibraryHeader(state.isScanning, actions)
            LibraryPages(state, actions, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LibraryPages(
    state: LibraryState,
    actions: LibraryActions,
    modifier: Modifier,
) {
    val pager = rememberRememberedPager()
    var playlists by remember { mutableStateOf<List<TrackGroup>?>(null) }
    // The files are live: read them again each time their page is shown.
    val showingPlaylists = LibraryPage.entries[pager.settledPage] == LibraryPage.Playlists
    LaunchedEffect(showingPlaylists, state.catalog.tracks) {
        if (!showingPlaylists) return@LaunchedEffect
        playlists =
            withContext(Dispatchers.IO) {
                loadPlaylists(Paths.get(state.musicRoot), state.catalog.tracks)
            }
    }

    var trackMenu by remember { mutableStateOf<TrackEntity?>(null) }
    var groupMenu by remember { mutableStateOf<TrackGroup?>(null) }
    var opened by remember { mutableStateOf<Opened?>(null) }
    val menus = remember { MenuTargets(track = { trackMenu = it }, group = { groupMenu = it }) }

    Box(modifier) {
        Column {
            PageTabs(pager)
            // The neighbours are composed ahead, so a swipe doesn't have to build a page as it moves.
            HorizontalPager(state = pager, modifier = Modifier.weight(1f), beyondViewportPageCount = 1) { index ->
                PageContent(LibraryPage.entries[index], state, playlists, actions, menus)
            }
        }
        val open = opened?.let { ref -> groupsOn(ref.page, state.catalog, playlists).firstOrNull { it.key == ref.key } }
        if (open != null) {
            GroupScreen(open, state.currentId, actions, menus, onBack = { opened = null })
            BackHandler { opened = null }
        }
    }

    trackMenu?.let { TrackMenu(it, actions, onDismiss = { trackMenu = null }) }
    groupMenu?.let { group ->
        val page = LibraryPage.entries[pager.currentPage]
        GroupMenu(group, actions, onOpen = { opened = Opened(page, group.key) }, onDismiss = { groupMenu = null })
    }
}

private fun groupsOn(
    page: LibraryPage,
    catalog: Catalog,
    playlists: List<TrackGroup>?,
): List<TrackGroup> =
    when (page) {
        LibraryPage.Playlists -> catalog.rated + playlists.orEmpty()
        LibraryPage.Albums -> catalog.albums
        LibraryPage.Recent -> catalog.recentAlbums
        LibraryPage.Artists -> catalog.artists
        LibraryPage.Genres -> catalog.genres
        LibraryPage.Folders -> catalog.folders
        LibraryPage.Favorites, LibraryPage.Tracks -> emptyList()
    }

@Suppress("LongParameterList") // one page and everything it can show
@Composable
private fun PageContent(
    page: LibraryPage,
    state: LibraryState,
    playlists: List<TrackGroup>?,
    actions: LibraryActions,
    menus: MenuTargets,
) {
    val catalog = state.catalog
    val groups = groupsOn(page, catalog, playlists)
    when (page) {
        LibraryPage.Favorites -> TrackPage(catalog.favorites, state.currentId, actions, menus, NO_FAVORITES)
        LibraryPage.Tracks -> TrackPage(catalog.tracks, state.currentId, actions, menus, "No songs")
        LibraryPage.Albums, LibraryPage.Recent -> AlbumGrid(groups, actions, menus)
        LibraryPage.Playlists -> {
            val empty = if (playlists == null) "Reading playlists..." else NO_PLAYLISTS
            GroupList(groups, round = false, actions, menus, empty)
        }
        LibraryPage.Artists, LibraryPage.Genres, LibraryPage.Folders ->
            GroupList(groups, page == LibraryPage.Artists, actions, menus, "Nothing here")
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
        containerColor = MaterialTheme.colorScheme.background,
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
    isScanning: Boolean,
    actions: LibraryActions,
) {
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
    isScanning: Boolean,
    onScan: () -> Unit,
    modifier: Modifier,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ScreenPadding),
        ) {
            if (isScanning) {
                CircularProgressIndicator()
                Text(text = "Scanning...", style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(text = "No music found", style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onScan) { Text(text = "Scan Music folder") }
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
