package dev.nocturne.player.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.SearchKind
import dev.nocturne.library.browse.SearchResults
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.searchPattern
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind
import dev.nocturne.player.lyrics.LyricMatches
import dev.nocturne.player.lyrics.rememberLyricMatches
import dev.nocturne.player.ui.EmptyRow
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.GrippedColumn
import dev.nocturne.player.ui.LocalSelection
import dev.nocturne.player.ui.SectionTitle
import dev.nocturne.player.ui.isWide
import dev.nocturne.player.ui.picks

/** Everything matching what is typed, of the kinds switched on. */
@Composable
fun SearchPage(
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { actions.playlists.reload() }
    val context = LocalContext.current
    var leftOut by rememberSaveable { mutableStateOf(SearchFilters.startingWithout(context)) }
    val wanted = SearchKind.entries.filter { it.name !in leftOut }.toSet()
    var byLyrics by rememberSearchSwitch(BY_LYRICS_KEY)
    var byPattern by rememberSearchSwitch(BY_PATTERN_KEY)
    val index = rememberSearchIndex(state.catalog)
    val results = rememberResults(query, byPattern, index) { state.allPlaylists }
    val lyrics = rememberLyricMatches(query, byLyrics, byPattern, state.catalog.tracks)
    val field: @Composable (Modifier) -> Unit = { modifier ->
        SearchField(query, { query = it }, actions.navigator::back, asTyped = byPattern, modifier)
    }
    val choices: @Composable (Modifier) -> Unit = { modifier ->
        val change: (List<String>) -> Unit = {
            leftOut = it
            SearchFilters.leaveOut(context, it)
        }
        SearchChips(leftOut, change, modifier) {
            SearchModes(byLyrics, lyrics, { byLyrics = it }, byPattern, { byPattern = it })
        }
    }
    val shown = results.only(wanted)
    Column(Modifier.fillMaxSize()) {
        // On its side, the keyboard leaves no room for a second row.
        if (isWide()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                field(Modifier.weight(1f))
                choices(Modifier.weight(1f))
            }
        } else {
            field(Modifier.fillMaxWidth())
            choices(Modifier.fillMaxWidth())
        }
        if (query.isNotBlank() && shown.isEmpty && lyrics.songs.isEmpty()) {
            val unfinished = byPattern && searchPattern(query) == null
            EmptyRow(
                when {
                    unfinished -> "Not a complete pattern yet."
                    wanted.isEmpty() && !byLyrics -> "Choose something above to search."
                    else -> "Nothing matches."
                },
            )
        }
        Results(shown, lyrics, state.currentId, actions, menus)
    }
}

/** Whether lyrics are searched too, and whether what is typed is a regular expression. */
@Composable
private fun SearchModes(
    byLyrics: Boolean,
    matches: LyricMatches,
    onLyrics: (Boolean) -> Unit,
    byPattern: Boolean,
    onPattern: (Boolean) -> Unit,
) {
    SmallChip("Lyrics", selected = byLyrics, onClick = { onLyrics(!byLyrics) })
    SmallChip("Regex", selected = byPattern, onClick = { onPattern(!byPattern) })
    if (matches.isReading) {
        Text(
            "Reading lyrics: ${matches.read} of ${matches.total}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SearchField(
    query: String,
    onChange: (String) -> Unit,
    onBack: () -> Unit,
    asTyped: Boolean,
    modifier: Modifier,
) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    // Not when coming back from a result, where the keyboard would be in the way.
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    Row(modifier.padding(end = Side, bottom = Gap), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Glyphs.Down, contentDescription = "Back", modifier = Modifier.rotate(BACK_ROTATION))
        }
        OutlinedTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            placeholder = { Text("Search") },
            // A keyboard that "corrects" a pattern breaks it.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = !asTyped, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { manager.clearFocus() }),
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onChange("") }) { Icon(Glyphs.Close, contentDescription = "Clear") }
                }
            },
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
    }
}

@Composable
private fun Results(
    results: SearchResults,
    lyrics: LyricMatches,
    currentId: String?,
    actions: LibraryActions,
    menus: Menus,
) {
    val manager = LocalFocusManager.current
    val selection = LocalSelection.current
    var expanded by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val open: (DetailKind, TrackGroup) -> Unit = { kind, group ->
        manager.clearFocus()
        actions.navigator.open(kind, group.key)
    }

    fun LazyListScope.groups(
        title: String,
        kind: DetailKind,
        found: List<TrackGroup>,
    ) {
        if (found.isEmpty()) return
        item(title) { SectionTitle(title) }
        val shown = if (title in expanded) found else found.take(FIRST_SHOWN)
        itemsIndexed(shown, key = { _, group -> "$title:${group.key}" }) { _, group ->
            GroupRow(
                group = group,
                round = kind == DetailKind.Artist || kind == DetailKind.AlbumArtist,
                onClick = { open(kind, group) },
                onLongClick = { menus.group(kind, group) },
            )
        }
        if (shown.size < found.size) {
            item("more:$title") {
                TextButton(onClick = { expanded = expanded + title }, modifier = Modifier.padding(start = Gap)) {
                    Text("Show all ${found.size}")
                }
            }
        }
    }

    // A song tapped plays on through the rest of its list.
    fun LazyListScope.songs(
        title: String,
        found: List<TrackEntity>,
        details: List<String> = emptyList(),
    ) {
        if (found.isEmpty()) return
        item(title) { SectionTitle(title) }
        itemsIndexed(found, key = { _, t -> "$title:${t.id}" }) { index, track ->
            TrackRow(
                track = track,
                isCurrent = currentId == track.id.toString(),
                onClick = {
                    manager.clearFocus()
                    actions.play(found, index)
                    actions.navigator.back()
                    actions.showPlayer()
                },
                onLongClick = {
                    manager.clearFocus()
                    menus.track(track) { selection.start(picks(found), track.id.toString()) }
                },
                detail = details.getOrNull(index),
            )
        }
    }

    GrippedColumn(Modifier.fillMaxSize()) {
        groups("Artists", DetailKind.Artist, results.artists)
        groups("Album artists", DetailKind.AlbumArtist, results.albumArtists)
        groups("Albums", DetailKind.Album, results.albums)
        groups("Playlists", DetailKind.Playlist, results.playlists)
        groups("Genres", DetailKind.Genre, results.genres)
        groups("Folders", DetailKind.Folder, results.folders)
        songs("Songs", results.songs)
        songs("In lyrics", lyrics.songs, lyrics.lines)
    }
}

private const val FIRST_SHOWN = 4
private const val BY_LYRICS_KEY = "search_lyrics"
private const val BY_PATTERN_KEY = "search_regex"
private const val BACK_ROTATION = 90f
private val Side = 16.dp
private val Gap = 8.dp
