package dev.nocturne.player.car

import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.count
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.car.CarEntry
import dev.nocturne.playback.car.CarLibraries
import dev.nocturne.playback.car.CarQueue
import dev.nocturne.player.library.LibraryPage

/**
 * The library laid out for a car (spec-ui §11): the first of the user's tabs
 * across the top, each page in the user's order, long lists cut into parts.
 *
 * Every id says what it names, so it still works after the tree is rebuilt.
 */
class CarTree(
    private val catalog: Catalog,
    private val playlists: List<TrackGroup>,
    private val tabs: List<LibraryPage>,
    orderOf: (LibraryPage) -> SortOrder,
) {
    private val lists = CarLists(catalog, playlists, orderOf)

    fun children(parent: String): List<CarEntry> {
        val (kind, rest) = carParts(parent)
        return when (kind) {
            CarLibraries.ROOT -> top()
            CAR_MORE -> tabs.drop(TOP_TABS - 1).map(::tab)
            CAR_TAB -> pageNamed(rest)?.let(::page).orEmpty()
            CAR_GROUP -> songList(parent)
            CAR_PART -> carParts(rest).let { (label, list) -> lists.parts(list)[label].orEmpty() }
            else -> emptyList()
        }
    }

    fun queue(id: String): CarQueue? {
        val (kind, rest) = carParts(id)
        return when (kind) {
            CAR_SHUFFLE -> lists.songsOf(rest).takeIf { it.isNotEmpty() }?.let { CarQueue(it.shuffled(), 0) }
            CAR_PLAY -> {
                val fields = rest.split(CAR_GAP, limit = PLAY_FIELDS)
                if (fields.size < PLAY_FIELDS) return null
                val (track, at, list) = fields
                val songs = lists.songsOf(list)
                val place = placeOf(songs, track.toLongOrNull(), at.toIntOrNull())
                if (place < 0) null else CarQueue(songs, place)
            }
            else -> null
        }
    }

    /** What to show for typed or spoken [words]. */
    fun search(words: String): List<CarEntry> {
        val found = lists.index.find(words, playlists)
        val folders =
            found.artists.take(SOME).map { lists.folder(LibraryPage.Artists, it) } +
                found.albums.take(SOME).map { lists.folder(LibraryPage.Albums, it) } +
                found.playlists.take(SOME).map { lists.folder(LibraryPage.Playlists, it) }
        val list = carId(CAR_SEARCH, words)
        return folders + found.songs.take(CAR_PART_SIZE).mapIndexed { at, track -> lists.song(track, at, list) }
    }

    /** "Play X": an artist, album or playlist of that very name, else the songs found. */
    fun spoken(words: String): CarQueue? {
        if (words.isBlank()) return queue(carId(CAR_SHUFFLE, carId(CAR_SONGS, LibraryPage.Tracks.name)))
        val found = lists.index.find(words, playlists)
        val named =
            (found.artists + found.albums + found.playlists).firstOrNull { it.name.equals(words.trim(), true) }
        val songs = named?.tracks ?: found.songs.ifEmpty { found.albums.firstOrNull()?.tracks.orEmpty() }
        return songs.takeIf { it.isNotEmpty() }?.let { CarQueue(it, 0) }
    }

    /** A car shows four tabs at most; past that the last one holds the rest. */
    private fun top(): List<CarEntry> =
        if (tabs.size <= TOP_TABS) {
            tabs.map(::tab)
        } else {
            tabs.take(TOP_TABS - 1).map(::tab) + CarEntry(CAR_MORE, "More", folder = true)
        }

    private fun tab(page: LibraryPage) =
        CarEntry(
            carId(CAR_TAB, page.name),
            page.title,
            folder = true,
            grid = page == LibraryPage.Albums || page == LibraryPage.Recent,
        )

    private fun page(page: LibraryPage): List<CarEntry> =
        when (page) {
            LibraryPage.Tracks, LibraryPage.Favorites -> songList(carId(CAR_SONGS, page.name))
            else -> inParts(carId(CAR_TAB, page.name), lists.groupsOf(page).map { lists.folder(page, it) })
        }

    private fun songList(list: String): List<CarEntry> {
        val songs = lists.songsOf(list)
        if (songs.isEmpty()) return emptyList()
        val shuffle = CarEntry(carId(CAR_SHUFFLE, list), "Shuffle all", count(songs.size, "song"))
        return listOf(shuffle) + inParts(list, songs.mapIndexed { at, track -> lists.song(track, at, list) })
    }

    /** [list] itself if it is short enough to look through, else folders of it. */
    private fun inParts(
        list: String,
        entries: List<CarEntry>,
    ): List<CarEntry> {
        if (entries.size <= CAR_PART_SIZE) return entries
        return lists.cut(list, entries).map { (label, part) ->
            val id = carId(CAR_PART, carId(label, list))
            CarEntry(id, label, "${part.size}", folder = true, artOf = part.first().artOf)
        }
    }

    /** Where the chosen song is now; the list may have changed since it was shown. */
    private fun placeOf(
        songs: List<TrackEntity>,
        track: Long?,
        at: Int?,
    ): Int = if (at != null && songs.getOrNull(at)?.id == track) at else songs.indexOfFirst { it.id == track }

    companion object {
        const val TOP_TABS = 4
        private const val PLAY_FIELDS = 3
        private const val SOME = 5
    }
}
