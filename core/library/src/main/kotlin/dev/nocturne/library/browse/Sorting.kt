package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/**
 * What a library page can be ordered by. [Name] is the order the page is built
 * in; [Added], [Rating] and [Songs] run newest, highest and most first.
 */
enum class SortKey { Name, Artist, Album, Added, Year, Rating, Length, Songs }

data class SortOrder(val key: SortKey = SortKey.Name, val reversed: Boolean = false)

private val descendingFirst = setOf(SortKey.Added, SortKey.Rating, SortKey.Songs)

private val inAlbum =
    compareBy<TrackEntity>({ it.discNumber ?: 1 }, { it.trackNumber ?: Int.MAX_VALUE })

/** [tracks] arrive in title order; equal songs stay in it. */
fun sortTracks(
    tracks: List<TrackEntity>,
    order: SortOrder,
): List<TrackEntity> {
    val album: (TrackEntity) -> String? = { it.album?.trim()?.lowercase()?.takeIf(String::isNotEmpty) }
    val byAlbum = comparing(false, album).then(inAlbum)
    val comparator: Comparator<TrackEntity> =
        when (order.key) {
            SortKey.Name, SortKey.Songs -> return if (order.reversed) tracks.asReversed() else tracks
            SortKey.Artist ->
                comparing<TrackEntity, String>(order.reversed) { tagValues(it.artist).firstOrNull()?.lowercase() }
                    .then(byAlbum)
            SortKey.Album -> comparing(order.reversed, album).then(inAlbum)
            SortKey.Added -> comparing(order.descends()) { it.lastModifiedMs }
            SortKey.Year -> comparing<TrackEntity, Int>(order.descends()) { it.year }.then(byAlbum)
            SortKey.Rating -> comparing(order.descends()) { it.rating.takeIf { stars -> stars > 0 } }
            SortKey.Length -> comparing(order.descends()) { it.durationMs }
        }
    return tracks.sortedWith(comparator)
}

/** Albums, artists, genres, folders or playlists. */
fun sortGroups(
    groups: List<TrackGroup>,
    order: SortOrder,
): List<TrackGroup> {
    val comparator: Comparator<TrackGroup> =
        when (order.key) {
            SortKey.Artist -> comparing(order.reversed) { it.detail.lowercase() }
            SortKey.Added -> comparing(order.descends()) { group -> group.tracks.maxOfOrNull { it.lastModifiedMs } }
            SortKey.Year -> comparing(order.descends()) { albumYear(it) }
            SortKey.Songs -> comparing(order.descends()) { it.tracks.size }
            else -> return if (order.reversed) groups.asReversed() else groups
        }
    return groups.sortedWith(comparator)
}

private fun SortOrder.descends(): Boolean = (key in descendingFirst) != reversed

/** Orders by [value]; things without one go last whichever way round it runs. */
private fun <T, V : Comparable<V>> comparing(
    descending: Boolean,
    value: (T) -> V?,
): Comparator<T> {
    val direction: Comparator<V> = if (descending) reverseOrder() else naturalOrder()
    return Comparator { a, b -> nullsLast(direction).compare(value(a), value(b)) }
}
