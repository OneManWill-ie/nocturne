package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/**
 * What a library page can be ordered by. [Name] is the order the page is built
 * in; [Added], [Rating] and [Songs] run newest, highest and most first.
 */
enum class SortKey { Name, Artist, Album, Added, Year, Rating, Length, Songs }

/** [then] settles songs that [key] leaves level; null is each key's usual order. */
data class SortOrder(
    val key: SortKey = SortKey.Name,
    val reversed: Boolean = false,
    val then: SortKey? = null,
    val thenReversed: Boolean = false,
)

private val descendingFirst = setOf(SortKey.Added, SortKey.Rating, SortKey.Songs)

private val inAlbum =
    compareBy<TrackEntity>({ it.discNumber ?: 1 }, { it.trackNumber ?: Int.MAX_VALUE })

private fun albumOf(track: TrackEntity): String? = track.album?.trim()?.lowercase()?.takeIf(String::isNotEmpty)

/** [tracks] arrive in title order; equal songs stay in it. */
fun sortTracks(
    tracks: List<TrackEntity>,
    order: SortOrder,
): List<TrackEntity> {
    val second = order.then?.takeIf { it != order.key }
    if (order.key == SortKey.Name && second == null) return if (order.reversed) tracks.asReversed() else tracks
    var comparator = trackComparator(order.key, order.reversed)
    if (second != null) comparator = comparator.then(trackComparator(second, order.thenReversed))
    // Then as the first key would have had it anyway.
    val usual =
        when (order.key) {
            SortKey.Artist, SortKey.Year -> comparing(false, ::albumOf).then(inAlbum)
            SortKey.Album -> inAlbum
            else -> null
        }
    if (usual != null) comparator = comparator.then(usual)
    return tracks.sortedWith(comparator)
}

private fun trackComparator(
    key: SortKey,
    reversed: Boolean,
): Comparator<TrackEntity> {
    val down = descends(key, reversed)
    return when (key) {
        SortKey.Name, SortKey.Songs -> comparing(down) { it.title.lowercase() }
        SortKey.Artist -> comparing(down) { tagValues(it.artist).firstOrNull()?.lowercase() }
        SortKey.Album -> comparing(down, ::albumOf)
        SortKey.Added -> comparing(down) { it.lastModifiedMs }
        SortKey.Year -> comparing(down) { it.year }
        SortKey.Rating -> comparing(down) { it.rating.takeIf { stars -> stars > 0 } }
        SortKey.Length -> comparing(down) { it.durationMs }
    }
}

/** Albums, artists, genres, folders or playlists. */
fun sortGroups(
    groups: List<TrackGroup>,
    order: SortOrder,
): List<TrackGroup> {
    val second = order.then?.takeIf { it != order.key }
    if (order.key == SortKey.Name && second == null) return if (order.reversed) groups.asReversed() else groups
    var comparator = groupComparator(order.key, order.reversed)
    if (second != null) comparator = comparator.then(groupComparator(second, order.thenReversed))
    return groups.sortedWith(comparator)
}

private fun groupComparator(
    key: SortKey,
    reversed: Boolean,
): Comparator<TrackGroup> {
    val down = descends(key, reversed)
    return when (key) {
        SortKey.Artist -> comparing(down) { it.detail.lowercase() }
        SortKey.Added -> comparing(down) { group -> group.tracks.maxOfOrNull { it.lastModifiedMs } }
        SortKey.Year -> comparing(down) { albumYear(it) }
        SortKey.Songs -> comparing(down) { it.tracks.size }
        else -> comparing(down) { it.name.lowercase() }
    }
}

private fun descends(
    key: SortKey,
    reversed: Boolean,
): Boolean = (key in descendingFirst) != reversed

/** Orders by [value]; things without one go last whichever way round it runs. */
private fun <T, V : Comparable<V>> comparing(
    descending: Boolean,
    value: (T) -> V?,
): Comparator<T> {
    val direction: Comparator<V> = if (descending) reverseOrder() else naturalOrder()
    return Comparator { a, b -> nullsLast(direction).compare(value(a), value(b)) }
}
