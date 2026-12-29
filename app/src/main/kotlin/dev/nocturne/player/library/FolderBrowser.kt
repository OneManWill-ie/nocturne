package dev.nocturne.player.library

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.filterGroups
import dev.nocturne.library.browse.filterTracks
import dev.nocturne.library.browse.foldersIn
import dev.nocturne.library.browse.sortGroups
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.FastScroll
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.LocalSelection
import dev.nocturne.player.ui.picks

/** The Folders tab a level at a time: what is in the music folder itself. */
@Composable
fun FolderTab(
    state: LibraryState,
    view: PageView,
    actions: LibraryActions,
    menus: Menus,
) {
    val root = state.musicRoot.trimEnd('/')
    val catalog = state.catalog
    val folders =
        remember(catalog.folderTree, root, view) {
            sortGroups(filterGroups(foldersIn(catalog.folderTree, root), view.filter), view.order)
        }
    val loose =
        remember(catalog.tracks, root, view) { filterTracks(catalog.tracks.filter { it.folder == root }, view.filter) }
    val empty = if (view.filter.isOn) NOTHING_MATCHES else "No folders"
    FolderList(folders, loose, state.currentId, actions, menus, view.order, empty) { track, letters ->
        sectionLetter(track.title, letters)
    }
}

/** One folder's page: the folders in it, then its own songs. Its buttons take in everything beneath. */
@Composable
fun FolderPage(
    folder: TrackGroup,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    // Folders here run as they do on the tab; songs as on the other pages of their kind.
    val order = remember { SortChoices(preferences).of(LibraryPage.Folders) }
    val name = "page_sort_${DetailKind.Folder.name}"
    var sort by remember { mutableStateOf(PageSort.load(preferences.getString(name, null))) }
    val folders =
        remember(state.catalog.folderTree, folder.key) {
            sortGroups(foldersIn(state.catalog.folderTree, folder.key), order)
        }
    val songs = remember(folder.tracks, sort) { pageSorted(folder.tracks.filter { it.folder == folder.key }, sort) }
    val everything = remember(folder.tracks, songs) { songs + folder.tracks.filter { it.folder != folder.key } }
    Column(Modifier.fillMaxSize()) {
        BackRow(actions.navigator::back, folder.name, folder.detail) {
            if (songs.size > 1) {
                PageSortButton(DetailKind.Folder, sort) {
                    sort = it
                    preferences.edit().putString(name, it.save()).apply()
                }
            }
            IconButton(onClick = { actions.addToQueue(everything) }) {
                Icon(Glyphs.QueueAdd, contentDescription = "Add to queue")
            }
            IconButton(onClick = { actions.shuffle(everything) }) {
                Icon(Glyphs.Shuffle, contentDescription = "Shuffle")
            }
            IconButton(onClick = { actions.play(everything) }) {
                Icon(Glyphs.Play, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
            }
        }
        // A new order starts at the top.
        key(sort) {
            FolderList(folders, songs, state.currentId, actions, menus, order, "No songs") { track, letters ->
                pageLabel(DetailKind.Folder, sort, track, letters)
            }
        }
    }
}

@Suppress("LongParameterList") // what a folder holds and what its rows do
@Composable
private fun FolderList(
    folders: List<TrackGroup>,
    songs: List<TrackEntity>,
    currentId: String?,
    actions: LibraryActions,
    menus: Menus,
    order: SortOrder,
    emptyText: String,
    songLabel: (TrackEntity, Int) -> String?,
) {
    if (folders.isEmpty() && songs.isEmpty()) return EmptyPage(emptyText)
    val state = key(order) { rememberLazyListState() }
    val selection = LocalSelection.current
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            items(folders, key = { it.key }) { folder ->
                FolderRow(
                    name = folder.name,
                    detail = listOfNotNull(folder.detail, sortedLength(folder, order)).joinToString(" · "),
                    onClick = { actions.navigator.open(DetailKind.Folder, folder.key) },
                    onLongClick = { menus.group(DetailKind.Folder, folder) },
                )
            }
            itemsIndexed(songs, key = { _, t -> t.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = currentId == track.id.toString(),
                    onClick = { actions.play(songs, index) },
                    onLongClick = {
                        menus.track(track, rest = songs.drop(index)) {
                            selection.start(picks(songs), track.id.toString())
                        }
                    },
                )
            }
        }
        val letter = { row: Int, letters: Int ->
            val folder = folders.getOrNull(row)
            when {
                folder == null -> songs.getOrNull(row - folders.size)?.let { songLabel(it, letters) }
                // Folders are in the order of their names as written.
                order.key == SortKey.Name -> plainLetter(folder.name, letters)
                else -> groupLabel(folder, order.key, letters = letters)
            }
        }
        FastScroll(state, Modifier.align(Alignment.CenterEnd), letter)
    }
}
