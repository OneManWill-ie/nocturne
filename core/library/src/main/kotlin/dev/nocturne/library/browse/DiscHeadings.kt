package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/**
 * The headings of an album's discs, each under the place in [tracks] where it
 * goes: none for a single disc. Where [named], a disc goes by its own title if
 * any of its songs has one, and by its number otherwise.
 */
fun discHeadings(
    tracks: List<TrackEntity>,
    named: Boolean,
): Map<Int, String> {
    val discs = tracks.groupBy { it.discNumber ?: 1 }
    if (discs.size < 2) return emptyMap()
    return discs.entries.associate { (disc, songs) ->
        val name = songs.firstNotNullOfOrNull { song -> song.discName?.takeIf { it.isNotBlank() } }
        tracks.indexOf(songs.first()) to (name?.takeIf { named } ?: "Disc $disc")
    }
}
