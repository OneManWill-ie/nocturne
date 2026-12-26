package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/**
 * The headings of an album's discs, each under the place in [tracks] where it
 * goes: none for a single disc. Where [named], a disc goes by the title all its
 * songs share, and by its number otherwise: a name only some have is the name of
 * a song in parts, which is tagged the same way.
 */
fun discHeadings(
    tracks: List<TrackEntity>,
    named: Boolean,
): Map<Int, String> {
    val discs = tracks.groupBy { it.discNumber ?: 1 }
    if (discs.size < 2) return emptyMap()
    return discs.entries.associate { (disc, songs) ->
        val name = songs.map { song -> song.discName?.takeIf { it.isNotBlank() } }.distinct().singleOrNull()
        tracks.indexOf(songs.first()) to (name?.takeIf { named } ?: "Disc $disc")
    }
}
