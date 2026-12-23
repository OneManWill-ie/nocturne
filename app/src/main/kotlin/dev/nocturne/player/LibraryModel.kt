@file:Suppress("MatchingDeclarationName") // the pages, their state and what they can do

package dev.nocturne.player

import androidx.media3.session.MediaController
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.addToQueue
import dev.nocturne.playback.playNext

/** The library's pages, in swipe order (spec-ui §1). */
enum class LibraryPage(val title: String) {
    Favorites("Favorites"),
    Playlists("Playlists"),
    Tracks("Tracks"),
    Albums("Albums"),
    Recent("Recently added"),
    Artists("Artists"),
    Genres("Genres"),
    Folders("Folders"),
}

/** Where the library's taps and menus go. */
class LibraryActions(
    private val player: MediaController?,
    val rescan: () -> Unit,
    val track: TrackActions,
) {
    fun play(
        tracks: List<TrackEntity>,
        index: Int = 0,
    ) {
        if (tracks.isNotEmpty()) player?.playAll(tracks, index)
    }

    fun shuffle(tracks: List<TrackEntity>) = play(tracks.shuffled())

    fun playNext(tracks: List<TrackEntity>) {
        player?.playNext(tracks)
    }

    fun addToQueue(tracks: List<TrackEntity>) {
        player?.addToQueue(tracks)
    }
}

/** What a long press landed on. */
class MenuTargets(
    val track: (TrackEntity) -> Unit,
    val group: (TrackGroup) -> Unit,
)

/** What the library is showing. */
class LibraryState(
    val catalog: Catalog,
    val currentId: String?,
    val isScanning: Boolean,
    val musicRoot: String,
)

/** What the activity knows about the library beyond its tracks. */
class AppLibrary(
    val musicRoot: String,
    val isScanning: Boolean,
    val rescan: () -> Unit,
    val track: TrackActions,
)

/** What can be changed about a single song, from the library or Now Playing. */
class TrackActions(
    val setFavorite: (TrackEntity, Boolean) -> Unit,
    val rate: (TrackEntity, Int) -> Unit,
)

/** The fast-scroll bubble: the first letter, or '#' for anything else. */
fun sectionLetter(title: String): String {
    val first = title.firstOrNull { !it.isWhitespace() } ?: return "#"
    return if (first.isLetter()) first.uppercase() else "#"
}
