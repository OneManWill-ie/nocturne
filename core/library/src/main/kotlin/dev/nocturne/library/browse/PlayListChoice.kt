package dev.nocturne.library.browse

import dev.nocturne.library.db.PlayEntity
import dev.nocturne.library.db.TrackEntity

/** Which of the lists made from the play history to build, and how long. */
data class PlayListChoice(
    val recent: Boolean = true,
    val most: Boolean = true,
    val length: Int = 100,
)

/** "Recently played" and "Most played", each only when there is something in it. */
fun playLists(
    tracks: List<TrackEntity>,
    plays: List<PlayEntity>,
    choice: PlayListChoice = PlayListChoice(),
): List<TrackGroup> {
    val byPath = tracks.associateBy { it.path }
    // History of files no longer in the library stays, but isn't listed.
    val known = plays.filter { it.path in byPath }

    fun list(
        name: String,
        wanted: Boolean,
        order: Comparator<PlayEntity>,
    ): TrackGroup? {
        if (!wanted || known.isEmpty()) return null
        val songs = known.sortedWith(order).take(choice.length).map { byPath.getValue(it.path) }
        return TrackGroup("plays:$name", name, count(songs.size, "song"), songs)
    }

    val latest = compareByDescending<PlayEntity> { it.lastPlayedMs }
    val oftenest = compareByDescending<PlayEntity> { it.count }.then(latest)
    return listOfNotNull(
        list("Recently played", choice.recent, latest),
        list("Most played", choice.most, oftenest),
    )
}
