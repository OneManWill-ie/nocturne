package dev.nocturne.player.library

import dev.nocturne.library.browse.NameOrder
import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.sortTracks
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.DetailKind

/** How the songs on a year, genre, folder or list page are ordered; a null key is the page's own order. */
data class PageSort(val key: SortKey? = null, val reversed: Boolean = false) {
    fun save(): String = "${key?.name.orEmpty()},$reversed"

    companion object {
        fun load(saved: String?): PageSort {
            val parts = saved.orEmpty().split(',')
            return PageSort(SortKey.entries.firstOrNull { it.name == parts[0] }, parts.getOrNull(1).toBoolean())
        }
    }
}

/** What a page of [kind] is in before anyone sorts it. */
fun usualOrderName(kind: DetailKind): String =
    when (kind) {
        DetailKind.Decade -> "Year, then album"
        DetailKind.Year, DetailKind.Genre -> "Album"
        DetailKind.Folder -> "Track number"
        else -> "List order"
    }

/** The other orders on offer, leaving out whichever is the page's own. */
fun pageSortKeys(kind: DetailKind): List<SortKey> {
    val all =
        listOf(
            SortKey.Name,
            SortKey.Artist,
            SortKey.Album,
            SortKey.Year,
            SortKey.Added,
            SortKey.Rating,
            SortKey.Length,
        )
    return if (kind == DetailKind.Year || kind == DetailKind.Genre) all - SortKey.Album else all
}

/** [tracks] arrive in the page's own order. */
fun pageSorted(
    tracks: List<TrackEntity>,
    sort: PageSort,
): List<TrackEntity> {
    val key = sort.key ?: return if (sort.reversed) tracks.asReversed() else tracks
    // Sorting expects titles in order, which is also how level songs then fall.
    return sortTracks(tracks.sortedBy { NameOrder.filed(it.title).lowercase() }, SortOrder(key, sort.reversed))
}

/** What the scroll bubble says for [track]; nothing where the order has no letters or numbers to it. */
fun pageLabel(
    kind: DetailKind,
    sort: PageSort,
    track: TrackEntity,
    letters: Int = 1,
): String? {
    sort.key?.let { return trackLabel(track, it, letters) }
    return when (kind) {
        DetailKind.Decade -> track.year?.toString()
        DetailKind.Year, DetailKind.Genre -> sectionLetter(track.album.orEmpty(), letters)
        else -> null
    }
}
