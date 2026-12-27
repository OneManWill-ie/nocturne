package dev.nocturne.player.car

import dev.nocturne.library.browse.Catalog
import dev.nocturne.library.browse.SearchIndex
import dev.nocturne.library.browse.SortKey
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.joinArtists
import dev.nocturne.library.browse.sortGroups
import dev.nocturne.library.browse.sortTracks
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.car.CarEntry
import dev.nocturne.player.library.LibraryPage
import dev.nocturne.player.library.sectionLetter

/** The songs and folders that the car's ids name. */
internal class CarLists(
    private val catalog: Catalog,
    private val playlists: List<TrackGroup>,
    private val orderOf: (LibraryPage) -> SortOrder,
) {
    val index by lazy { SearchIndex(catalog.tracks, catalog.artists, catalog.albums) }

    fun parts(list: String): Map<String, List<CarEntry>> {
        val (kind, rest) = carParts(list)
        val entries =
            if (kind == CAR_TAB) {
                pageNamed(rest)?.let { page -> groupsOf(page).map { folder(page, it) } }.orEmpty()
            } else {
                songsOf(list).mapIndexed { at, track -> song(track, at, list) }
            }
        return cut(list, entries)
    }

    /** By first letter where the list runs by name, else by place in it. */
    fun cut(
        list: String,
        entries: List<CarEntry>,
    ): Map<String, List<CarEntry>> =
        if (runsByName(list)) {
            entries.groupBy { sectionLetter(it.title) }
        } else {
            entries.chunked(CAR_PART_SIZE)
                .withIndex()
                .associate { (at, part) -> "${at * CAR_PART_SIZE + 1}-${at * CAR_PART_SIZE + part.size}" to part }
        }

    private fun runsByName(list: String): Boolean {
        val (kind, rest) = carParts(list)
        val page = pageNamed(rest).takeIf { kind == CAR_SONGS || kind == CAR_TAB }
        return page != null && page != LibraryPage.Recent && orderOf(page).key == SortKey.Name
    }

    fun songsOf(list: String): List<TrackEntity> {
        val (kind, rest) = carParts(list)
        return when (kind) {
            CAR_SONGS ->
                pageNamed(rest)?.let { page ->
                    val all = if (page == LibraryPage.Favorites) catalog.favorites else catalog.tracks
                    sortTracks(all, orderOf(page))
                }.orEmpty()
            CAR_GROUP ->
                carParts(rest).let { (name, key) ->
                    pageNamed(name)?.let(::groupsOf)?.firstOrNull { it.key == key }?.tracks.orEmpty()
                }
            CAR_SEARCH -> index.find(rest, playlists).songs.take(CAR_PART_SIZE)
            else -> emptyList()
        }
    }

    fun groupsOf(page: LibraryPage): List<TrackGroup> {
        val order = orderOf(page)
        return when (page) {
            LibraryPage.Albums -> sortGroups(catalog.albums, order)
            LibraryPage.Recent -> catalog.recentAlbums
            LibraryPage.Playlists -> catalog.smart + sortGroups(playlists, order)
            LibraryPage.Artists -> sortGroups(catalog.artists, order)
            LibraryPage.AlbumArtists -> sortGroups(catalog.albumArtists, order)
            LibraryPage.Genres -> sortGroups(catalog.genres, order)
            LibraryPage.Years -> sortGroups(catalog.years, order)
            LibraryPage.Decades -> sortGroups(catalog.decades, order)
            LibraryPage.Folders -> sortGroups(catalog.folders, order)
            LibraryPage.Favorites, LibraryPage.Tracks -> emptyList()
        }
    }

    fun folder(
        page: LibraryPage,
        group: TrackGroup,
    ) = CarEntry(
        carId(CAR_GROUP, carId(page.name, group.key)),
        group.name,
        group.detail,
        folder = true,
        artOf = group.tracks.firstOrNull()?.id,
    )

    fun song(
        track: TrackEntity,
        at: Int,
        list: String,
    ) = CarEntry(
        carId(CAR_PLAY, carId(track.id.toString(), carId(at.toString(), list))),
        track.title,
        listOfNotNull(joinArtists(track.artist), track.album).joinToString(" · "),
        artOf = track.id,
    )
}
