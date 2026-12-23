@file:Suppress("MatchingDeclarationName") // each page's order and the menu that sets it

package dev.nocturne.player

import android.content.SharedPreferences
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
        preferences.edit().putString("sort_${page.name}", "${order.key.name},${order.reversed}").apply()
    }

    private fun load(page: LibraryPage): SortOrder {
        val saved = preferences.getString("sort_${page.name}", null).orEmpty()
        val key = sortKeys(page).firstOrNull { it.name == saved.substringBefore(',') } ?: return SortOrder()
        return SortOrder(key, saved.substringAfter(',').toBoolean())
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
        LibraryPage.Artists, LibraryPage.Genres, LibraryPage.Playlists -> listOf(SortKey.Name, SortKey.Songs)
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

@Composable
fun SortMenu(
    page: LibraryPage,
    sorts: SortChoices,
    open: Boolean,
    onDismiss: () -> Unit,
) {
    val order = sorts.of(page)
    DropdownMenu(expanded = open, onDismissRequest = onDismiss) {
        for (key in sortKeys(page)) {
            DropdownMenuItem(
                text = { Text(label(page, key)) },
                leadingIcon = { if (key == order.key) Icon(Glyphs.Check, contentDescription = "Chosen") },
                onClick = {
                    onDismiss()
                    sorts.set(page, SortOrder(key))
                },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Reverse order") },
            leadingIcon = { if (order.reversed) Icon(Glyphs.Check, contentDescription = "On") },
            onClick = {
                onDismiss()
                sorts.set(page, order.copy(reversed = !order.reversed))
            },
        )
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

private const val MS_PER_MINUTE = 60_000L
