@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dev.nocturne.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.LibraryFilter
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.parseLength
import dev.nocturne.library.browse.typedLength

/** The header's funnel, with a dot while the page showing is narrowed. */
@Composable
fun FilterButton(
    page: LibraryPage,
    on: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Box {
            Icon(Glyphs.Filter, contentDescription = "Filter ${page.title}" + if (on) ", on" else "")
            if (on) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(DotSize)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
        }
    }
}

/** What [page] is narrowed to; the list behind changes as it is filled in. */
@Composable
fun FilterSheet(
    page: LibraryPage,
    choices: FilterChoices,
    genres: List<TrackGroup>,
    onDismiss: () -> Unit,
) {
    val filter = choices.of(page)
    val change = { next: LibraryFilter -> choices.set(page, next) }
    // Counted up by Clear, so the boxes start over.
    var cleared by remember { mutableIntStateOf(0) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = SheetSide).padding(bottom = SheetSide),
            verticalArrangement = Arrangement.spacedBy(SectionGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Filter ${page.title.lowercase()}",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        change(LibraryFilter())
                        cleared++
                    },
                    enabled = filter.isOn,
                ) { Text("Clear") }
            }
            // A list of genres or years isn't narrowed by its own kind.
            if (page != LibraryPage.Genres && genres.isNotEmpty()) GenreChips(genres, filter, change)
            key(cleared) {
                if (page != LibraryPage.Years && page != LibraryPage.Decades) Years(filter, change)
                Lengths(page, filter, change)
            }
        }
    }
}

@Composable
private fun GenreChips(
    genres: List<TrackGroup>,
    filter: LibraryFilter,
    change: (LibraryFilter) -> Unit,
) {
    var all by remember { mutableStateOf(false) }
    // The biggest first; a chosen one stays in sight when the rest are folded away.
    val ranked = remember(genres) { genres.sortedByDescending { it.tracks.size } }
    val few = { at: Int, genre: TrackGroup -> at < GENRES_FIRST || genre.key in filter.genres }
    val shown = if (all) ranked else ranked.filterIndexed(few)
    Column {
        Heading("Genre")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(FieldGap)) {
            for (genre in shown) {
                val on = genre.key in filter.genres
                FilterChip(
                    selected = on,
                    onClick = {
                        val next = if (on) filter.genres - genre.key else filter.genres + genre.key
                        change(filter.copy(genres = next))
                    },
                    label = { Text(genre.name) },
                    colors = chosenChipColors(),
                )
            }
            if (ranked.size > GENRES_FIRST) {
                TextButton(onClick = { all = !all }) { Text(if (all) "Fewer" else "All ${ranked.size}") }
            }
        }
    }
}

@Composable
private fun Years(
    filter: LibraryFilter,
    change: (LibraryFilter) -> Unit,
) {
    var from by remember { mutableStateOf(filter.fromYear?.toString().orEmpty()) }
    var to by remember { mutableStateOf(filter.toYear?.toString().orEmpty()) }
    // Half a year typed is no year yet.
    val year = { text: String -> text.toIntOrNull()?.takeIf { text.length == YEAR_DIGITS } }
    Column {
        Heading("Year")
        Row(horizontalArrangement = Arrangement.spacedBy(FieldGap)) {
            Field("From", from, KeyboardType.Number) { typed ->
                from = typed.filter(Char::isDigit).take(YEAR_DIGITS)
                change(filter.copy(fromYear = year(from)))
            }
            Field("To", to, KeyboardType.Number) { typed ->
                to = typed.filter(Char::isDigit).take(YEAR_DIGITS)
                change(filter.copy(toYear = year(to)))
            }
        }
    }
}

@Composable
private fun Lengths(
    page: LibraryPage,
    filter: LibraryFilter,
    change: (LibraryFilter) -> Unit,
) {
    var least by remember { mutableStateOf(filter.minMs?.let(::typedLength).orEmpty()) }
    var most by remember { mutableStateOf(filter.maxMs?.let(::typedLength).orEmpty()) }
    val wrong = { text: String -> text.isNotBlank() && parseLength(text) == null }
    val songs = page == LibraryPage.Tracks || page == LibraryPage.Favorites
    Column {
        Heading("Length")
        Row(horizontalArrangement = Arrangement.spacedBy(FieldGap)) {
            Field("At least", least, KeyboardType.Decimal, wrong(least)) {
                least = it
                change(filter.copy(minMs = parseLength(it)))
            }
            Field("At most", most, KeyboardType.Decimal, wrong(most)) {
                most = it
                change(filter.copy(maxMs = parseLength(it)))
            }
        }
        SettingNote(
            if (songs) {
                "A song's length: minutes, or 3.30 for 3 min 30 s"
            } else {
                "All the songs together: minutes, or 1.05.00 for 1 h 5 min"
            },
        )
    }
}

@Composable
private fun RowScope.Field(
    label: String,
    text: String,
    keyboard: KeyboardType,
    wrong: Boolean = false,
    onType: (String) -> Unit,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onType,
        label = { Text(label) },
        singleLine = true,
        isError = wrong,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

private const val GENRES_FIRST = 8
private const val YEAR_DIGITS = 4
private val SheetSide = 20.dp
private val SectionGap = 12.dp
private val FieldGap = 8.dp
private val DotSize = 8.dp
