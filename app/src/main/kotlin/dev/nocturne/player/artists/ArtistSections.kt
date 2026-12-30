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
    /** Their own songs, which the buttons play. */
    val own: List<TrackEntity>,
    /** Whether the page lists those songs under the albums. */
    val listSongs: Boolean,
    val bands: BandParts,
    /** Down to the members' other work, when there is any. */
    val jump: (() -> Unit)?,
) {
    val songs: List<TrackEntity> get() = if (listSongs) own else emptyList()

    /** Every list on the page, so that picking can run from one into another. */
    val all: List<TrackEntity> get() = own + bands.times.flatMap { it.songs }
}

/** Members, buttons, albums, songs, the bands they were in, then what the members have done elsewhere. */
internal fun LazyListScope.artistSections(
    page: ArtistContents,
    rows: BandRows,
    selection: Selection,
    sort: @Composable () -> Unit,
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
        item { Heading("Albums", page.jump.takeIf { noSongs }, sort) }
        albumGrid(page.albums, page.perRow, rows)
    }
    if (!noSongs) {
        // Whichever section comes first carries the sort button.
        item { Heading("All songs", page.jump, sort.takeIf { page.albums.isEmpty() }) }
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SectionTitle(title) }
        if (jump != null) TextButton(onClick = jump) { Text("Members' other work ↓") }
        sort?.invoke()
    }
}

/** How the albums and the songs under them are ordered. */
@Composable
internal fun SortButton(order: AlbumSort) {
    val byName = order.byName
    val descending = order.descending
    val onSort = order.choose
    var open by remember { mutableStateOf(false) }

    @Composable
    fun choice(
        label: String,
        chosen: Boolean,
        pick: () -> Unit,
    ) = DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { if (chosen) Icon(Glyphs.Check, contentDescription = "Chosen") },
        onClick = {
            open = false
            pick()
        },
    )

    Box {
        IconButton(onClick = { open = true }) { Icon(Glyphs.Sort, contentDescription = "Sort albums") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choice("Year", !byName) { onSort(false, descending) }
            choice("Name", byName) { onSort(true, descending) }
            HorizontalDivider()
            choice("Ascending", !descending) { onSort(byName, false) }
            choice("Descending", descending) { onSort(byName, true) }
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
