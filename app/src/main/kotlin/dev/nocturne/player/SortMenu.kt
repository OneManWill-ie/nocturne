@file:Suppress("MatchingDeclarationName") // each page's order and the menu that sets it

package dev.nocturne.player

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumYear
import dev.nocturne.library.browse.tagValues
import dev.nocturne.library.db.TrackEntity

/** Every page keeps its own order (spec-ui §1). */
class SortChoices(private val preferences: SharedPreferences) {
    private var orders by mutableStateOf(LibraryPage.entries.associateWith(::load))

    fun of(page: LibraryPage): SortOrder = orders.getValue(page)

    fun set(
        page: LibraryPage,
        order: SortOrder,
    ) {
        orders = orders + (page to order)
        val saved = listOf(order.key.name, order.reversed, order.then?.name.orEmpty(), order.thenReversed)
        preferences.edit().putString("sort_${page.name}", saved.joinToString(",")).apply()
    }

    private fun load(page: LibraryPage): SortOrder {
        val saved = preferences.getString("sort_${page.name}", null).orEmpty().split(',')
        // Entries saved before there was a second key stop short.
        val part = { at: Int -> saved.getOrElse(at) { "" } }

        fun key(name: String) = sortKeys(page).firstOrNull { it.name == name }

        val first = key(part(0)) ?: return SortOrder()
        return SortOrder(first, part(1).toBoolean(), key(part(2)), part(SECOND_REVERSED).toBoolean())
    }
}

/** What [page] can be ordered by; none for a page that is an order itself. */
fun sortKeys(page: LibraryPage): List<SortKey> =
    when (page) {
        LibraryPage.Favorites, LibraryPage.Tracks ->
            listOf(
                SortKey.Name,
                SortKey.Artist,
                SortKey.Album,
                SortKey.Added,
                SortKey.Year,
                SortKey.Rating,
                SortKey.Length,
            )
        LibraryPage.Albums -> listOf(SortKey.Name, SortKey.Artist, SortKey.Year, SortKey.Added)
        LibraryPage.Folders -> listOf(SortKey.Name, SortKey.Songs, SortKey.Added)
        LibraryPage.Artists, LibraryPage.AlbumArtists, LibraryPage.Genres, LibraryPage.Playlists ->
            listOf(SortKey.Name, SortKey.Songs)
        LibraryPage.Recent -> emptyList()
    }

private fun label(
    page: LibraryPage,
    key: SortKey,
): String =
    when (key) {
        SortKey.Name ->
            if (page == LibraryPage.Tracks || page == LibraryPage.Favorites) "Title" else "Name"
        SortKey.Added -> "Date added"
        SortKey.Songs -> "Number of songs"
        else -> key.name
    }

/** A first key and what settles ties; the list behind changes as they're picked. */
@Composable
fun SortDialog(
    page: LibraryPage,
    sorts: SortChoices,
    /** What the page's own order is called, where it isn't by name. */
    usual: String? = null,
    onDismiss: () -> Unit,
) {
    val named = { key: SortKey -> usual?.takeIf { key == SortKey.Name } ?: label(page, key) }
    val order = sorts.of(page)
    val stars = LocalAppearance.current.stars
    // Left in while it is the one chosen, so the choice can still be seen.
    val keys = sortKeys(page).filter { it != SortKey.Rating || stars || it == order.key }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sort ${page.title.lowercase()}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Heading("Sort by")
                Chips(keys, order.key, named) {
                    // A second key that has become the first is no longer one.
                    sorts.set(page, order.copy(key = it, reversed = false, then = order.then.takeIf { t -> t != it }))
                }
                Reversed(order.reversed) { sorts.set(page, order.copy(reversed = it)) }
                Heading("When level, then by")
                val seconds = listOf<SortKey?>(null) + keys.filter { it != order.key }
                Chips(seconds, order.then, { if (it == null) "Usual order" else named(it) }) {
                    sorts.set(page, order.copy(then = it, thenReversed = false))
                }
                if (order.then != null) {
                    Reversed(order.thenReversed) { sorts.set(page, order.copy(thenReversed = it)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ChipGap)) {
        for (option in options) {
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                colors = chosenChipColors(),
            )
        }
    }
}

@Composable
private fun Reversed(
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(on, onValueChange = onChange).padding(vertical = ChipGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
    ) {
        Checkbox(checked = on, onCheckedChange = null)
        Text("Reversed")
    }
}

/** What the fast-scroll bubble shows, to suit the order. */
fun trackLabel(
    track: TrackEntity,
    key: SortKey,
): String =
    when (key) {
        SortKey.Artist -> sectionLetter(tagValues(track.artist).firstOrNull().orEmpty())
        SortKey.Album -> sectionLetter(track.album.orEmpty())
        SortKey.Year -> track.year?.toString() ?: "?"
        SortKey.Added -> yearOf(track.lastModifiedMs)
        SortKey.Rating -> if (track.rating > 0) "${track.rating}★" else "-"
        SortKey.Length -> track.durationMs?.let { "${it / MS_PER_MINUTE}m" } ?: "?"
        SortKey.Name, SortKey.Songs -> sectionLetter(track.title)
    }

fun groupLabel(
    group: TrackGroup,
    key: SortKey,
): String =
    when (key) {
        SortKey.Artist -> sectionLetter(group.detail)
        SortKey.Year -> albumYear(group)?.toString() ?: "?"
        SortKey.Added -> yearOf(group.tracks.maxOfOrNull { it.lastModifiedMs } ?: 0L)
        SortKey.Songs -> group.tracks.size.toString()
        else -> sectionLetter(group.name)
    }

private fun yearOf(millis: Long): String =
    java.util.Calendar.getInstance().apply { timeInMillis = millis }.get(java.util.Calendar.YEAR).toString()

private const val SECOND_REVERSED = 3
private const val MS_PER_MINUTE = 60_000L
private val ChipGap = 8.dp

/** The default is too close to the background's own colour to read as chosen. */
@Composable
fun chosenChipColors(): SelectableChipColors =
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    )
