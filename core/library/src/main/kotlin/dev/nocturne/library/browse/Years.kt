package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

private val byYearThenAlbum =
    compareBy<TrackEntity>({ it.year }, { it.album?.let { name -> NameOrder.filed(name).lowercase() } })
        .thenBy { it.discNumber ?: 1 }
        .thenBy { it.trackNumber ?: Int.MAX_VALUE }

/** One group per year that has songs, earliest first. */
fun yearGroups(tracks: List<TrackEntity>): List<TrackGroup> = spans(tracks, 1) { "$it" }

/** One per decade: "1980s". */
fun decadeGroups(tracks: List<TrackEntity>): List<TrackGroup> = spans(tracks, DECADE) { "${it}s" }

private fun spans(
    tracks: List<TrackEntity>,
    width: Int,
    name: (Int) -> String,
): List<TrackGroup> =
    tracks
        .filter { (it.year ?: 0) > 0 }
        .groupBy { it.year!! - it.year % width }
        .toSortedMap()
        .map { (start, songs) ->
            val albums = songs.mapNotNull { albumKey(it) }.distinct().size
            val detail = "${count(albums, "album")} · ${count(songs.size, "song")}"
            TrackGroup("$start", name(start), detail, songs.sortedWith(byYearThenAlbum))
        }

private const val DECADE = 10
