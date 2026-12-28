package dev.nocturne.library.playlist

import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity

/** One thing done to a playlist, applied alike to the screen and to the file. */
sealed interface PlaylistChange {
    data class Move(val from: Int, val to: Int) : PlaylistChange

    data class Remove(val index: Int) : PlaylistChange

    /** Several entries in one save, so that one Undo brings them all back. */
    data class RemoveSeveral(val indices: Set<Int>) : PlaylistChange

    /** Path lines written another way; each still means the song it did. */
    data class Repath(val renamed: Map<String, String>) : PlaylistChange

    /** [lines] carry the path text that will be written. */
    data class Append(val lines: List<PlaylistLine>) : PlaylistChange
}

fun PlaylistDocument.changed(change: PlaylistChange): PlaylistDocument =
    when (change) {
        is PlaylistChange.Move -> moved(change.from, change.to)
        is PlaylistChange.Remove -> removed(change.index)
        // Last first, so the places still to go don't move.
        is PlaylistChange.RemoveSeveral -> change.indices.sortedDescending().fold(this) { doc, i -> doc.removed(i) }
        is PlaylistChange.Append -> appended(change.lines.map { it.path })
        is PlaylistChange.Repath -> copy(entries = entries.map { it.copy(path = change.renamed[it.path] ?: it.path) })
    }

/** The playlist as it will read once [change] is saved. */
fun TrackGroup.changed(change: PlaylistChange): TrackGroup {
    val now = lines.orEmpty()
    val next =
        when (change) {
            is PlaylistChange.Move -> now.toMutableList().apply { add(change.to, removeAt(change.from)) }
            is PlaylistChange.Remove -> now.filterIndexed { i, _ -> i != change.index }
            is PlaylistChange.RemoveSeveral -> now.filterIndexed { i, _ -> i !in change.indices }
            is PlaylistChange.Append -> now + change.lines
            is PlaylistChange.Repath -> now.map { it.copy(path = change.renamed[it.path] ?: it.path) }
        }
    return playlistGroup(key, next)
}

/** Those of [tracks] the playlist doesn't hold yet, each once. */
fun TrackGroup.lacking(tracks: List<TrackEntity>): List<TrackEntity> {
    val held = this.tracks.map { it.id }.toHashSet()
    return tracks.distinctBy { it.id }.filterNot { it.id in held }
}

/** Every line of the file that means one of [ids]. */
fun TrackGroup.placesOf(ids: Set<Long>): Set<Int> {
    val all = lines.orEmpty()
    return all.indices.filter { all[it].track?.id in ids }.toSet()
}
