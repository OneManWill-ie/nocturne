package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.db.arrivedMs

/**
 * What a library page can be ordered by. [Name] is the order the page is built
 * in; [Added], [Rating] and [Songs] run newest, highest and most first.
 */
enum class SortKey { Name, Artist, Album, Added, Year, Rating, Length, Songs }

/** How things level on a key fall when no second key is chosen. */
enum class Usual { Name, AlbumOrder, TrackNumber }

/** [songs] is false for a page of albums, artists and the like, which fall back on their names. */
fun usualAfter(
    key: SortKey,
    songs: Boolean,
): Usual =
    when {
        !songs -> Usual.Name
        key == SortKey.Artist || key == SortKey.Year -> Usual.AlbumOrder
        key == SortKey.Album -> Usual.TrackNumber
        else -> Usual.Name
    }

/**
 * What can settle ties after [key], the one in force when nothing is picked
 * first: null for a usual order with no key of its own. A page with [ownOrder]
 * (a playlist's) has no ties while it is in it, so nothing is offered then.
 */
fun tieKeys(
    keys: List<SortKey>,
    key: SortKey,
    songs: Boolean,
    ownOrder: Boolean,
): List<SortKey?> {
    if (key == SortKey.Name) {
        return if (ownOrder) emptyList() else listOf<SortKey?>(null) + (keys - SortKey.Name)
    }
    val others = keys - key
    val byName = usualAfter(key, songs) == Usual.Name && !ownOrder
    return if (byName) listOf<SortKey?>(SortKey.Name) + (others - SortKey.Name) else listOf<SortKey?>(null) + others
}

/** All of a group's songs end to end; null when none has been measured. */
fun groupLength(group: TrackGroup): Long? = group.tracks.mapNotNull { it.durationMs }.takeIf { it.isNotEmpty() }?.sum()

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

private fun albumOf(track: TrackEntity): String? = track.album?.trim()?.takeIf(String::isNotEmpty)?.let(NameOrder::key)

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
        when (usualAfter(order.key, songs = true)) {
            Usual.AlbumOrder -> comparing(false, ::albumOf).then(inAlbum)
            Usual.TrackNumber -> inAlbum
            Usual.Name -> null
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
        SortKey.Name, SortKey.Songs -> comparing(down) { NameOrder.key(it.title) }
        SortKey.Artist -> comparing(down) { tagValues(it.artist).firstOrNull()?.let(NameOrder::key) }
        SortKey.Album -> comparing(down, ::albumOf)
        SortKey.Added -> comparing(down) { it.arrivedMs }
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
        SortKey.Artist -> comparing(down) { NameOrder.key(it.detail) }
        SortKey.Added -> comparing(down) { group -> group.tracks.maxOfOrNull { it.arrivedMs } }
        SortKey.Year -> comparing(down) { albumYear(it) }
        SortKey.Songs -> comparing(down) { it.tracks.size }
        SortKey.Length -> comparing(down, ::groupLength)
        else -> comparing(down) { NameOrder.key(it.name) }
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
