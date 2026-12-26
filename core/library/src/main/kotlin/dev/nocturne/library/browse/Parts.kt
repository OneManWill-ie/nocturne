package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/** What a song's tags say of the longer one it is part of: the [whole]'s name and this [part]'s. */
data class PartTag(val whole: String, val part: String)

/** How one part's row is drawn: [heading] goes over the first, and [last] ends the group. */
data class PartRow(val title: String, val heading: String?, val last: Boolean)

/**
 * The rows of an album's [tracks] that are parts of a longer song, by place;
 * [tags] is theirs in the same order. Parts count when two or more follow one
 * another on a disc. A song with others between its parts is left as it is.
 */
fun partRows(
    tracks: List<TrackEntity>,
    tags: List<PartTag?>,
): Map<Int, PartRow> {
    val tagged = tags.take(tracks.size).withIndex().mapNotNull { (at, tag) -> tag?.let { at to it } }
    val wholes = tagged.groupBy { (at, tag) -> (tracks[at].discNumber ?: 1) to tag.whole.trim().lowercase() }
    return wholes.values
        .filter { it.size > 1 && it.last().first - it.first().first == it.size - 1 }
        .flatMap { parts ->
            parts.mapIndexed { n, (at, tag) ->
                at to PartRow(tag.part, tag.whole.takeIf { n == 0 }, n == parts.lastIndex)
            }
        }
        .toMap()
}
