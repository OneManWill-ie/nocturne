package dev.nocturne.player.library

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.LibraryFilter
import dev.nocturne.library.browse.filterGroups
import dev.nocturne.library.browse.filterTracks
import dev.nocturne.library.browse.newestFirst
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.ui.Glyphs

/** What arrived last, as albums or as songs, with the lot to play or shuffle. */
@Composable
fun RecentPage(
    state: LibraryState,
    filter: LibraryFilter,
    actions: LibraryActions,
    menus: Menus,
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    var asSongs by remember { mutableStateOf(preferences.getBoolean(RECENT_SONGS, false)) }
    val catalog = state.catalog
    val albums = remember(catalog.recentAlbums, filter) { filterGroups(catalog.recentAlbums, filter) }
    val songs =
        remember(catalog.tracks, filter, asSongs) {
            if (asSongs) newestFirst(filterTracks(catalog.tracks, filter)) else emptyList()
        }
    // In the order they are shown.
    val shown = { if (asSongs) songs else albums.flatMap { it.tracks } }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Side, end = End),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Gap),
        ) {
            for ((label, songsChosen) in listOf("Albums" to false, "Songs" to true)) {
                FilterChip(
                    selected = asSongs == songsChosen,
                    onClick = {
                        asSongs = songsChosen
                        preferences.edit().putBoolean(RECENT_SONGS, songsChosen).apply()
                    },
                    label = { Text(label) },
                )
            }
            Row(Modifier.weight(1f), Arrangement.End) {
                IconButton(onClick = { actions.shuffle(shown()) }) {
                    Icon(Glyphs.Shuffle, contentDescription = "Shuffle recently added")
                }
                IconButton(onClick = { actions.play(shown()) }) {
                    Icon(Glyphs.Play, "Play recently added", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        val nothing = if (filter.isOn) NOTHING_MATCHES else "Nothing added yet"
        if (asSongs) {
            val label = { track: TrackEntity, _: Int -> addedLabel(track) }
            TrackPage(songs, state.currentId, actions, menus, nothing, labelOf = label, shuffleRow = false)
        } else {
            AlbumGrid(albums, actions, menus, emptyText = nothing, labelOf = { album, _ -> addedLabel(album) })
        }
    }
}

private const val RECENT_SONGS = "recent_as_songs"
private val Side = 16.dp
private val End = 8.dp
private val Gap = 8.dp
