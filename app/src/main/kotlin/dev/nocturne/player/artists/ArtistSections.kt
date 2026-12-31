@file:Suppress("MatchingDeclarationName") // what the page lists and how it is ordered

package dev.nocturne.player.artists

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumYear
import dev.nocturne.library.browse.count
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.library.AlbumTile
import dev.nocturne.player.library.BandChoices
import dev.nocturne.player.library.TrackRow
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.PlayButtons
import dev.nocturne.player.ui.SectionTitle
import dev.nocturne.player.ui.Selection

/** What an artist's page lists under its header. */
internal class ArtistContents(
    val albums: List<TrackGroup>,
    val perRow: Int,
    /** Their own songs in album order, which the buttons play. */
    val own: List<TrackEntity>,
    /** Those songs as listed under the albums, in the order chosen; empty when they aren't. */
    val songs: List<TrackEntity>,
    val bands: BandParts,
    /** Down to the members' other work, when there is any. */
    val jump: (() -> Unit)?,
) {
    /** Every list on the page, so that picking can run from one into another. */
    val all: List<TrackEntity> get() = songs.ifEmpty { own } + bands.times.flatMap { it.songs }
}

/** The order of the albums, and that of the songs under them. */
internal class ArtistSorts(
    val albums: AlbumSort,
    val songs: SongSort,
)

/** Members, buttons, albums, songs, the bands they were in, then what the members have done elsewhere. */
internal fun LazyListScope.artistSections(
    page: ArtistContents,
    rows: BandRows,
    selection: Selection,
    sorts: ArtistSorts,
) {
    page.bands.listed?.let { band -> item { MembersList(band, BandChoices.settings, rows) } }
    // A member who is only named in a tag has nothing to play.
    if (page.own.isNotEmpty()) {
        item {
            PlayButtons(
                onPlay = { rows.actions.play(page.own) },
                onShuffle = { rows.actions.shuffle(page.own) },
                onQueue = { rows.actions.addToQueue(page.own) },
            )
        }
    }
    val noSongs = page.songs.isEmpty()
    if (page.albums.isNotEmpty()) {
        // With no songs listed there is no other heading to carry the way down.
        item { Heading("Albums", page.jump.takeIf { noSongs }) { SortButton(sorts.albums) } }
        albumGrid(page.albums, page.perRow, rows)
    }
    if (!noSongs) {
        // With no albums listed, their order is chosen here, as it is the songs' too.
        val albums = sorts.albums.takeIf { page.albums.isEmpty() }
        item { Heading("All songs", page.jump) { SongSortButton(sorts.songs, albums) } }
        songRows(page, rows, selection)
    }
    withBands(page.bands.times, page.all, selection, rows)
    memberActivity(page.bands.activity, rows)
}

private fun LazyListScope.songRows(
    page: ArtistContents,
    rows: BandRows,
    selection: Selection,
) {
    val songs = page.songs
    itemsIndexed(songs, key = { _, t -> t.id }) { index, track ->
        TrackRow(
            track = track,
            isCurrent = rows.state.currentId == track.id.toString(),
            onClick = { rows.actions.play(songs, index) },
            onLongClick = {
                rows.menus.track(track, rest = songs.drop(index)) {
                    selection.start(pagePicks(page.all), track.id.toString())
                }
            },
        )
    }
}

/** Rows of covers, scrolling with the rest of the page. */
private fun LazyListScope.albumGrid(
    albums: List<TrackGroup>,
    perRow: Int,
    rows: BandRows,
) {
    items(albums.chunked(perRow), key = { "albums:${it.first().key}" }) { row ->
        Row(Modifier.fillMaxWidth().padding(horizontal = GridPadding)) {
            for (album in row) {
                Box(Modifier.weight(1f)) {
                    AlbumTile(
                        album = album,
                        onClick = { rows.actions.navigator.open(DetailKind.Album, album.key) },
                        onLongClick = { rows.menus.group(DetailKind.Album, album) },
                        subtitle = albumYear(album)?.toString() ?: count(album.tracks.size, "song"),
                    )
                }
            }
            // A short last row keeps its covers the same size as the others.
            repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** A section's name, then the way down to the members' work and the sort button, where there are either. */
@Composable
private fun Heading(
    title: String,
    jump: (() -> Unit)?,
    sort: (@Composable () -> Unit)?,
) {
    // In from the edge, where the scroll grip takes every touch.
    Row(Modifier.padding(end = GripRoom), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SectionTitle(title) }
        if (jump != null) TextButton(onClick = jump) { Text("Members' other work ↓") }
        sort?.invoke()
    }
}

/** How the albums are ordered. */
@Composable
private fun SortButton(order: AlbumSort) {
    SortMenu("Sort albums") { choice ->
        choice("Year", !order.byName) { order.choose(false, order.descending) }
        choice("Name", order.byName) { order.choose(true, order.descending) }
        HorizontalDivider()
        choice("Ascending", !order.descending) { order.choose(order.byName, false) }
        choice("Descending", order.descending) { order.choose(order.byName, true) }
    }
}

/** How "All songs" is ordered; [albums] is there when no albums are listed to carry their own button. */
@Composable
private fun SongSortButton(
    sort: SongSort,
    albums: AlbumSort?,
) {
    SortMenu("Sort songs") { choice ->
        for (order in SongOrder.entries) {
            choice(order.label, sort.order == order) { sort.choose(order, false) }
        }
        if (sort.order != SongOrder.Albums) {
            HorizontalDivider()
            choice("Reversed", sort.reversed) { sort.choose(sort.order, !sort.reversed) }
        } else if (albums != null) {
            HorizontalDivider()
            choice("Albums by year", !albums.byName) { albums.choose(false, albums.descending) }
            choice("Albums by name", albums.byName) { albums.choose(true, albums.descending) }
            choice("Newest or last first", albums.descending) { albums.choose(albums.byName, !albums.descending) }
        }
    }
}

/** A sort button and its menu; choosing closes it. */
@Composable
private fun SortMenu(
    description: String,
    content: @Composable (choice: @Composable (String, Boolean, () -> Unit) -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Glyphs.Sort, contentDescription = description) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            content { label, chosen, pick ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = { if (chosen) Icon(Glyphs.Check, contentDescription = "Chosen") },
                    onClick = {
                        open = false
                        pick()
                    },
                )
            }
        }
    }
}

/** The order an artist's albums are shown in, kept for every artist. */
internal class AlbumSort(
    val byName: Boolean,
    val descending: Boolean,
    val choose: (byName: Boolean, descending: Boolean) -> Unit,
)

@Composable
internal fun rememberAlbumSort(): AlbumSort {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    var byName by remember { mutableStateOf(preferences.getBoolean(BY_NAME, false)) }
    var descending by remember { mutableStateOf(preferences.getBoolean(DESCENDING, false)) }
    return AlbumSort(byName, descending) { name, down ->
        byName = name
        descending = down
        preferences.edit().putBoolean(BY_NAME, name).putBoolean(DESCENDING, down).apply()
    }
}

private const val BY_NAME = "artist_albums_by_name"
private const val DESCENDING = "artist_albums_descending"
private val GridPadding = 10.dp
private val GripRoom = 16.dp
