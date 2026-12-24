package dev.nocturne.player

import android.content.Context
import android.os.Build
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.filterGroups
import dev.nocturne.library.browse.filterTracks
import dev.nocturne.library.browse.sortGroups
import dev.nocturne.library.browse.sortTracks
import dev.nocturne.library.db.TrackEntity
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    val tabs = remember { TabChoices(preferences) }
    val filters = tabs.filters
    val sorts = remember { SortChoices(preferences) }
    val shown = tabs.shown
    val pager = rememberRememberedPager(shown)
    val pages = rememberSaveableStateHolder()
    val stack = actions.navigator.stack
    val open = stack.lastOrNull()
    val selection = LocalSelection.current
    // Picking belongs to the list it began in; leaving that list ends it.
    LaunchedEffect(pager.currentPage, open) { selection.clear() }
    // The files are live: read them again each time they're about to be shown.
    val showingPlaylists = shown.getOrNull(pager.settledPage) == LibraryPage.Playlists
    LaunchedEffect(showingPlaylists, open?.kind == DetailKind.Playlist, state.catalog.tracks) {
        if (showingPlaylists || open?.kind == DetailKind.Playlist) actions.playlists.reload()
    }

    Box(modifier.fillMaxSize().safeDrawingPadding()) {
        // Not drawn under an open page, which has no background of its own to hide it.
        Column(Modifier.drawWithContent { if (open == null) drawContent() }) {
            if (state.catalog.tracks.isEmpty()) {
                EmptyLibrary(state, actions, Modifier.weight(1f))
            } else {
                var sorting by remember { mutableStateOf(false) }
                var filtering by remember { mutableStateOf(false) }
                val page = shown[pager.currentPage.coerceAtMost(shown.lastIndex)]
                val buttons = @Composable {
                    HeaderButtons(state, actions) {
                        FilterButton(page, filters.of(page).isOn) { filtering = true }
                        if (sortKeys(page).isNotEmpty()) {
                            IconButton(onClick = { sorting = true }) {
                                Icon(Glyphs.Sort, contentDescription = "Sort ${page.title}")
                            }
                        }
                    }
                }
                // On its side there is no height to spare for a title, and the buttons sit by the tabs.
                val wide = isWide()
                if (!wide) LibraryHeader(buttons)
                val playlistOrder = page == LibraryPage.Favorites && actions.playlists.favoritesKey != null
                if (sorting) SortDialog(page, sorts, "Playlist order".takeIf { playlistOrder }) { sorting = false }
                if (filtering) FilterSheet(page, filters, state.catalog.genres) { filtering = false }
                val view = { of: LibraryPage -> PageView(sorts.of(of), filters.of(of)) }
                val beside = buttons.takeIf { wide }
                LibraryPages(pager, shown, state, actions, menus, view, { sorting = true }, beside, Modifier.weight(1f))
            }
        }
        if (open != null) {
            // Keeps each page's scroll while others are opened on top of it.
            pages.SaveableStateProvider("${stack.size}:${open.kind}:${open.key}") {
                DetailScreen(open, state, actions, menus, tabs)
            }
        }
    }
    // Not by the order handlers were registered in: that had Back turning hidden pages.
    val reachable = !LocalCovered.current && !selection.isActive
    BackHandler(enabled = open != null && reachable) { actions.navigator.back() }
}

@Suppress("LongParameterList") // the pager and everything its pages show
@Composable
private fun LibraryPages(
    pager: PagerState,
    shown: List<LibraryPage>,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
    viewOf: (LibraryPage) -> PageView,
    onSort: () -> Unit,
    beside: (@Composable () -> Unit)?,
    modifier: Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { PageTabs(pager, shown, onSort) }
            beside?.invoke()
        }
        // The neighbours are composed ahead, so a swipe doesn't have to build a page as it moves.
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 1,
            key = { pageKey(shown, it) },
        ) { index ->
            val page = shown.getOrNull(index) ?: return@HorizontalPager
            PageContent(page, viewOf(page), state, actions, menus)
        }
    }
}

@Suppress("CyclomaticComplexMethod") // a branch a page
@Composable
private fun PageContent(
    page: LibraryPage,
    view: PageView,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    val catalog = state.catalog
    val order = view.order
    val filter = view.filter
    val empty = { text: String -> if (filter.isOn) NOTHING_MATCHES else text }

    @Composable
    fun songs(
        tracks: List<TrackEntity>,
        emptyText: String,
        /** The list's own order, which "by name" leaves it in, has no letters to it. */
        ownOrder: Boolean = false,
    ) {
        val sorted = remember(tracks, view) { sortTracks(filterTracks(tracks, filter), order) }
        val unmarked = ownOrder && order.key == SortKey.Name
        TrackPage(sorted, state.currentId, actions, menus, empty(emptyText), order) {
            if (unmarked) null else trackLabel(it, order.key)
        }
    }

    @Composable
    fun viewed(unsorted: List<TrackGroup>): List<TrackGroup> {
        val kept = remember(unsorted, filter) { filterGroups(unsorted, filter) }
        return remember(kept, order) { sortGroups(kept, order) }
    }

    @Composable
    fun groups(
        unsorted: List<TrackGroup>,
        kind: DetailKind,
        emptyText: String,
    ) {
        val numbered = kind == DetailKind.Year || kind == DetailKind.Decade
        val byPath = kind == DetailKind.Folder && order.key == SortKey.Name
        GroupList(viewed(unsorted), kind, actions, menus, empty(emptyText), order, {
            if (byPath) folderLabel(it) else groupLabel(it, order.key, numbered)
        })
    }

    when (page) {
        LibraryPage.Favorites -> songs(catalog.favorites, NO_FAVORITES, actions.playlists.favoritesKey != null)
        LibraryPage.Tracks -> songs(catalog.tracks, "No songs")
        LibraryPage.Albums ->
            AlbumGrid(viewed(catalog.albums), actions, menus, order, empty("No albums"))
        // Its order is what it is, so only the filter applies.
        LibraryPage.Recent -> {
            val recent = remember(catalog.recentAlbums, filter) { filterGroups(catalog.recentAlbums, filter) }
            AlbumGrid(recent, actions, menus, emptyText = empty("No albums"), labelOf = ::addedLabel)
        }
        LibraryPage.Playlists -> PlaylistList(view, state, actions, menus)
        LibraryPage.Artists -> groups(catalog.artists, DetailKind.Artist, "No artists")
        LibraryPage.AlbumArtists -> groups(catalog.albumArtists, DetailKind.AlbumArtist, "No album artists")
        LibraryPage.Genres -> groups(catalog.genres, DetailKind.Genre, "No genres")
        LibraryPage.Years -> groups(catalog.years, DetailKind.Year, "No songs with a year")
        LibraryPage.Decades -> groups(catalog.decades, DetailKind.Decade, "No songs with a year")
        LibraryPage.Folders ->
            if (BrowseFolders.levels) {
                FolderTab(state, view, actions, menus)
            } else {
                groups(catalog.folders, DetailKind.Folder, "No folders")
            }
    }
}

@Composable
private fun PlaylistList(
    view: PageView,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    var naming by remember { mutableStateOf(false) }
    val order = view.order
    val filter = view.filter
    val empty =
        when {
            state.playlists == null -> "Reading playlists..."
            filter.isOn -> NOTHING_MATCHES
            else -> NO_PLAYLISTS
        }
    // The rated lists stay on top; the order is for the files.
    val playlists =
        remember(state.catalog.smart, state.playlists, view) {
            filterGroups(state.catalog.smart, filter) +
                sortGroups(filterGroups(state.playlists.orEmpty(), filter), order)
        }
    // The lists on top are in no order of names or numbers.
    val label = { list: TrackGroup -> groupLabel(list, order.key).takeIf { list !in state.catalog.smart } }
    GroupList(playlists, DetailKind.Playlist, actions, menus, empty, order, label) {
        ActionRow(Glyphs.Plus, "New playlist") { naming = true }
    }
    if (naming) {
        NameDialog("New playlist", "Create", "", { naming = false }) { actions.playlists.create(it, emptyList()) }
    }
}

/** Comes back on the page last looked at; Tracks the first time, or if it's gone. */
@Composable
private fun rememberRememberedPager(shown: List<LibraryPage>): PagerState {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    // A new view of tabs is a new pager, opened on the same page.
    val pager =
        key(shown) {
            val initial =
                remember {
                    val last = shown.indexOfFirst { it.name == preferences.getString(PAGE_KEY, null) }
                    if (last >= 0) last else shown.indexOf(LibraryPage.Tracks).coerceAtLeast(0)
                }
            rememberPagerState(initial) { shown.size }
        }
    LaunchedEffect(pager, pager.settledPage) {
        shown.getOrNull(pager.settledPage)?.let { preferences.edit().putString(PAGE_KEY, it.name).apply() }
    }
    return pager
}

@Composable
private fun PageTabs(
    pager: PagerState,
    shown: List<LibraryPage>,
    onSort: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    ScrollableTabRow(
        selectedTabIndex = pager.currentPage.coerceAtMost(shown.lastIndex),
        containerColor = Color.Transparent,
        edgePadding = TabEdge,
        divider = {},
    ) {
        shown.forEachIndexed { index, page ->
            Tab(
                selected = pager.currentPage == index,
                // A tap on the page you're on sorts it.
                onClick = {
                    if (pager.currentPage == index) {
                        if (sortKeys(page).isNotEmpty()) onSort()
                    } else {
                        scope.launch { pager.animateScrollToPage(index) }
                    }
                },
                selectedContentColor = MaterialTheme.colorScheme.onBackground,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = IDLE_TAB_ALPHA),
                text = { Text(page.title.uppercase(), style = MaterialTheme.typography.titleSmall) },
            )
        }
    }
}

@Composable
private fun LibraryHeader(buttons: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = ScreenPadding, end = TabEdge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Library", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        buttons()
    }
}

@Composable
private fun HeaderButtons(
    state: LibraryState,
    actions: LibraryActions,
    pageButtons: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (state.isScanning) CircularProgressIndicator()
        IconButton(onClick = { actions.navigator.open(DetailKind.Search, "") }) {
            Icon(Glyphs.Search, contentDescription = "Search")
        }
        pageButtons()
        IconButton(onClick = { actions.navigator.open(DetailKind.Settings, "") }) {
            Icon(Glyphs.Settings, contentDescription = "Settings")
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
                // Enough for someone testing to report what was tried.
                Text(
                    text = "In ${state.musicRoot}\nAndroid ${Build.VERSION.RELEASE} · ${Build.MODEL}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = ScreenPadding),
                )
                Button(onClick = actions.rescan) { Text("Scan ${state.musicRoot.substringAfterLast('/')}") }
                TextButton(onClick = actions.chooseFolder) { Text("Choose folder") }
            }
        }
    }
}

// Not "page": earlier builds kept a number under that name.
private const val PAGE_KEY = "page_name"
private const val IDLE_TAB_ALPHA = 0.6f
internal const val NOTHING_MATCHES = "Nothing here matches the filter."
private const val NO_FAVORITES = "No favorites yet. Long-press a song, or tap the heart while it plays."
private const val NO_PLAYLISTS = "No .m3u or .m3u8 files found in the Music folder."
private val ScreenPadding = 16.dp
private val TabEdge = 4.dp
