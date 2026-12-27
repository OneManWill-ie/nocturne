package dev.nocturne.player.playlists

import dev.nocturne.library.browse.NameOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity

/** The order the add-to-playlist panel lists playlists in. */
enum class PlaylistOrder(val label: String) {
    Name("A to Z"),
    NameReversed("Z to A"),
    Size("Most songs first"),
}

fun ordered(
    playlists: List<TrackGroup>,
    order: PlaylistOrder,
): List<TrackGroup> {
    val byName = playlists.sortedBy { NameOrder.filed(it.name).lowercase() }
    return when (order) {
        PlaylistOrder.Name -> byName
        PlaylistOrder.NameReversed -> byName.asReversed()
        PlaylistOrder.Size -> byName.sortedByDescending { it.tracks.size }
    }
}

/** Which of [tracks] aren't in [playlist] yet. */
fun notIn(
    playlist: TrackGroup,
    tracks: List<TrackEntity>,
): List<TrackEntity> {
    val have = playlist.tracks.mapTo(HashSet()) { it.id }
    return tracks.filterNot { it.id in have }
}

/** Where [tracks] sit among [playlist]'s lines, every time they appear. */
fun placesOf(
    playlist: TrackGroup,
    tracks: List<TrackEntity>,
): Set<Int> {
    val wanted = tracks.mapTo(HashSet()) { it.id }
    val lines = playlist.lines.orEmpty()
    return lines.indices.filter { lines[it].track?.id in wanted }.toSet()
}

/**
 * A playlist's tick after a tap; null is "leave the file as it is". [whole] is
 * whether it holds every song already, so a second tap always takes the first
 * one back, and a list holding only some of them never loses any.
 */
fun tappedTick(
    whole: Boolean,
    tick: Boolean?,
): Boolean? = if (tick == null) !whole else null
