@file:Suppress("MatchingDeclarationName") // the pages, their state and what they can do

package dev.nocturne.player.library

import androidx.media3.session.MediaController
import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.NameOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.albumKey
import dev.nocturne.library.browse.count
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.scan.ScanStatus
import dev.nocturne.playback.addToQueue
import dev.nocturne.playback.playNext
import dev.nocturne.player.Destination
import dev.nocturne.player.DetailKind
import dev.nocturne.player.Navigator
import dev.nocturne.player.pictures.PictureAssigner
import dev.nocturne.player.playlists.PlaylistShelf
import dev.nocturne.player.queue.QueueUndo
import dev.nocturne.player.queue.playAll

/** The library's pages, in swipe order (spec-ui §1). */
enum class LibraryPage(val title: String) {
    Favorites("Favourites"),
    Playlists("Playlists"),
    Tracks("Tracks"),
    Albums("Albums"),
    Recent("Recently added"),
    Artists("Artists"),
    AlbumArtists("Album artists"),
    Genres("Genres"),
    Years("Years"),
    Decades("Decades"),
    Folders("Folders"),
}

/** Where the library's taps and menus go. */
@Suppress("LongParameterList") // everything the library can reach
class LibraryActions(
    private val player: MediaController?,
    val rescan: () -> Unit,
    val chooseFolder: () -> Unit,
    val track: TrackActions,
    val navigator: Navigator,
    val playlists: PlaylistShelf,
    val pictures: PictureAssigner,
    /** Says what has happened, where nothing on screen would show it. */
    private val announce: (String) -> Unit,
    /** Brings Now Playing up. */
    val showPlayer: () -> Unit,
) {
    fun play(
        tracks: List<TrackEntity>,
        index: Int = 0,
    ) {
        if (tracks.isNotEmpty()) player?.playAll(tracks, index)
    }

    fun shuffle(tracks: List<TrackEntity>) = play(tracks.shuffled())

    fun playNext(tracks: List<TrackEntity>) {
        player?.let(QueueUndo::note)
        player?.playNext(tracks)
    }

    fun addToQueue(tracks: List<TrackEntity>) {
        val queue = player ?: return
        if (tracks.isEmpty()) return
        QueueUndo.note(queue)
        queue.addToQueue(tracks)
        announce("Added ${count(tracks.size, "song")} to the queue")
    }

    fun openAlbum(track: TrackEntity) {
        albumKey(track)?.let { navigator.open(DetailKind.Album, it) }
    }

    /** [name] is one value of an artist tag. */
    fun openArtist(name: String) = navigator.open(DetailKind.Artist, name.lowercase())
}

/** What the library is showing. */
class LibraryState(
    val catalog: Catalog,
    val currentId: String?,
    val isScanning: Boolean,
    val musicRoot: String,
    /** Null until the files have been read. */
    val playlists: List<TrackGroup>?,
) {
    private val artistNames by lazy { (catalog.artists + catalog.albumArtists).mapTo(HashSet()) { it.key } }

    /** Whether there is a page to go to for [name]. */
    fun hasArtist(name: String): Boolean = name.lowercase() in artistNames

    /** The rated lists first, then the files. */
    val allPlaylists: List<TrackGroup> get() = catalog.smart + playlists.orEmpty()

    fun groups(kind: DetailKind): List<TrackGroup> =
        when (kind) {
            DetailKind.Artist -> catalog.artists
            DetailKind.AlbumArtist -> catalog.albumArtists
            DetailKind.Album -> catalog.albums
            DetailKind.Genre -> catalog.genres
            DetailKind.Year -> catalog.years
            DetailKind.Decade -> catalog.decades
            DetailKind.Folder -> if (BrowseFolders.levels) catalog.folderTree else catalog.folders
            DetailKind.Playlist -> allPlaylists
            else -> emptyList()
        }

    fun group(destination: Destination): TrackGroup? {
        val found = groups(destination.kind).firstOrNull { it.key == destination.key }
        // A name can be an album artist without performing on any song.
        if (found != null || destination.kind != DetailKind.Artist) return found
        return catalog.albumArtists.firstOrNull { it.key == destination.key }
    }
}

/** What the activity knows about the library beyond its tracks. */
class AppLibrary(
    val scan: LibraryScan,
    val chooseFolder: () -> Unit,
    val track: TrackActions,
    val playlists: PlaylistShelf,
    val pictures: PictureAssigner,
    val musicRoot: String,
)

/** Scanning as the screens see it. */
class LibraryScan(
    val isScanning: Boolean,
    val rescan: () -> Unit,
    /** A scan asked for: under way, or finished and not yet put away. */
    val status: ScanStatus?,
    val dismiss: () -> Unit,
)

/** What can be changed about a single song, from the library or Now Playing. */
class TrackActions(
    val setFavorite: (List<TrackEntity>, Boolean) -> Unit,
    val rate: (TrackEntity, Int) -> Unit,
)

/** The fast-scroll bubble: a name's first letter or two as it is filed, or '#' for anything else. */
fun sectionLetter(
    title: String,
    letters: Int = 1,
): String = plainLetter(NameOrder.filed(title), letters)
