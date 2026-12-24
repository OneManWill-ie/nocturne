package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/** The albums any of [tracks] are on, oldest first; undated ones last. */
fun albumsHolding(
    tracks: List<TrackEntity>,
    albums: List<TrackGroup>,
): List<TrackGroup> {
    val wanted = tracks.mapNotNullTo(HashSet(), ::albumKey)
    // [albums] is already in name order, which the stable sort keeps within a year.
    return albums.filter { it.key in wanted }.sortedBy { albumYear(it) ?: Int.MAX_VALUE }
}

fun albumYear(album: TrackGroup): Int? = album.tracks.firstNotNullOfOrNull { it.year }

/** An artist's albums by year or by name, either way round; undated ones stay last. */
fun orderAlbums(
    albums: List<TrackGroup>,
    byName: Boolean,
    descending: Boolean,
): List<TrackGroup> {
    val named = albums.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { NameOrder.filed(it.name) })
    if (byName) return if (descending) named.reversed() else named
    val years: Comparator<Int> = if (descending) reverseOrder() else naturalOrder()
    return named.sortedWith(compareBy(nullsLast(years), ::albumYear))
}

/**
 * [tracks] in the order [albums] are listed, songs on no album last. Each
 * album's songs keep the order they came in.
 */
fun songsInAlbumOrder(
    tracks: List<TrackEntity>,
    albums: List<TrackGroup>,
): List<TrackEntity> {
    val place = albums.withIndex().associate { (at, album) -> album.key to at }
    return tracks.sortedBy { place[albumKey(it)] ?: Int.MAX_VALUE }
}

/** A playlist a song is in, and the line of it the song first appears on, counting from nought. */
data class Place(
    val playlist: TrackGroup,
    val line: Int,
)

/** Every one of [playlists] that holds the song [trackId]. */
fun placesOf(
    trackId: Long,
    playlists: List<TrackGroup>,
): List<Place> =
    playlists.mapNotNull { list ->
        val line = list.lines.orEmpty().indexOfFirst { it.track?.id == trackId }
        if (line < 0) null else Place(list, line)
    }
