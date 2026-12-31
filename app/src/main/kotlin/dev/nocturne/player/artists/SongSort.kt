@file:Suppress("MatchingDeclarationName") // the order of an artist's "All songs"

package dev.nocturne.player.artists

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.sortTracks
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.library.rememberPlayHistory

/** What an artist's "All songs" can be put in order of; [Albums] follows the albums above. */
internal enum class SongOrder(val label: String, val key: SortKey? = null) {
    Albums("Album order"),
    Plays("Most played"),
    Added("Date added", SortKey.Added),
    Year("Release year", SortKey.Year),
    Length("Length", SortKey.Length),
}

/**
 * [songs], given in album order, put into [order]; level ones stay in album
 * order. Most played and newest added come first unless [reversed].
 */
internal fun orderSongs(
    songs: List<TrackEntity>,
    order: SongOrder,
    reversed: Boolean,
    plays: Map<String, Int>,
): List<TrackEntity> {
    val key = order.key
    return when {
        key != null -> sortTracks(songs, SortOrder(key, reversed))
        order == SongOrder.Albums -> songs
        reversed -> songs.sortedBy { plays[it.path] ?: 0 }
        else -> songs.sortedByDescending { plays[it.path] ?: 0 }
    }
}

/** The order of "All songs", kept for every artist. */
internal class SongSort(
    val order: SongOrder,
    val reversed: Boolean,
    val choose: (order: SongOrder, reversed: Boolean) -> Unit,
)

@Composable
internal fun rememberSongSort(): SongSort {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    var order by remember {
        val kept = preferences.getString(ORDER, null)
        mutableStateOf(SongOrder.entries.firstOrNull { it.name == kept } ?: SongOrder.Albums)
    }
    var reversed by remember { mutableStateOf(preferences.getBoolean(REVERSED, false)) }
    return SongSort(order, reversed) { next, down ->
        order = next
        reversed = down
        preferences.edit().putString(ORDER, next.name).putBoolean(REVERSED, down).apply()
    }
}

/** [songs] as [sort] has them. */
@Composable
internal fun rememberOrdered(
    songs: List<TrackEntity>,
    sort: SongSort,
): List<TrackEntity> {
    val history = rememberPlayHistory().plays
    return remember(songs, sort.order, sort.reversed, history) {
        orderSongs(songs, sort.order, sort.reversed, history.associate { it.path to it.count })
    }
}

private const val ORDER = "artist_songs_order"
private const val REVERSED = "artist_songs_reversed"
