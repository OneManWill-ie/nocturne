package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.SearchIndex
import dev.nocturne.library.browse.SearchResults
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.searchPattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What can be searched in [catalog], folded the first time something is typed. */
@Composable
internal fun rememberSearchIndex(catalog: Catalog): Lazy<SearchIndex> {
    val levels = BrowseFolders.levels
    return remember(catalog, levels) {
        // The folders that have pages, which depends on how they are browsed.
        val folders = if (levels) catalog.folderTree else catalog.folders
        lazy {
            SearchIndex(
                catalog.tracks,
                catalog.artists,
                catalog.albums,
                catalog.albumArtists,
                folders,
                catalog.genres,
            )
        }
    }
}

/** Everything [query] finds, as words or as a regular expression. */
@Composable
internal fun rememberResults(
    query: String,
    byPattern: Boolean,
    index: Lazy<SearchIndex>,
    playlists: () -> List<TrackGroup>,
): SearchResults {
    val lists = playlists()
    val results by produceState(SearchResults(), query, byPattern, index, lists) {
        value =
            withContext(Dispatchers.Default) {
                if (!byPattern) return@withContext index.value.find(query, lists)
                searchPattern(query)?.let { index.value.matching(it, lists) } ?: SearchResults()
            }
    }
    return results
}

/** A switch on the search page that stays how it was left. */
@Composable
internal fun rememberSearchSwitch(key: String): MutableState<Boolean> {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    val state = remember(key) { mutableStateOf(preferences.getBoolean(key, false)) }
    return remember(state) {
        object : MutableState<Boolean> by state {
            override var value: Boolean
                get() = state.value
                set(on) {
                    state.value = on
                    preferences.edit().putBoolean(key, on).apply()
                }
        }
    }
}
