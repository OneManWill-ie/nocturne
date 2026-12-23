package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class RelatedTest {
    private fun track(
        title: String,
        album: String?,
        year: Int? = null,
        number: Int = 1,
        artist: String = "A",
    ) = TrackEntity(
        path = "/m/$title.mp3",
        folder = "/m",
        title = title,
        artist = artist,
        albumArtist = "A",
        album = album,
        year = year,
        trackNumber = number,
        sizeBytes = 1,
        lastModifiedMs = 0,
        dateScannedMs = 0,
    )

    private val tracks =
        listOf(
            track("loose", null),
            track("new2", "Newer", 2020, 2),
            track("new1", "Newer", 2020, 1),
            track("old", "Older", 2001),
            track("undated", "Aardvark"),
            track("other", "Elsewhere", 1990, artist = "B"),
        )

    @Test
    fun anArtistsAlbumsAreOldestFirstWithSongsToMatch() {
        val catalog = buildCatalog(tracks, "/m")
        val songs = catalog.artists.single { it.name == "A" }.tracks
        val albums = albumsHolding(songs, catalog.albums)
        assertEquals(listOf("Older", "Newer", "Aardvark"), albums.map { it.name })
        assertEquals(
            listOf("old", "new1", "new2", "undated", "loose"),
            songsInAlbumOrder(songs, albums).map { it.title },
        )
    }

    @Test
    fun aListCanStandInForTheStoredFavorites() {
        val stored = tracks.mapIndexed { i, track -> track.copy(id = i + 1L, favorite = i == 0) }
        val listed = listOf(stored[2], stored[1], stored[2])
        val marked = markFavorites(stored, listed)

        assertEquals(listOf(2L, 3L), marked.filter { it.favorite }.map { it.id })
        assertEquals(listOf(3L, 2L), buildCatalog(marked, "/m", listed).favorites.map { it.id })
        assertEquals(listOf(1L), buildCatalog(stored, "/m").favorites.map { it.id })
    }

    @Test
    fun albumsCanBeListedByYearOrNameEitherWayRound() {
        val catalog = buildCatalog(tracks, "/m")
        val albums = albumsHolding(catalog.artists.single { it.name == "A" }.tracks, catalog.albums)

        fun names(
            byName: Boolean,
            descending: Boolean,
        ) = orderAlbums(albums, byName, descending).map { it.name }

        assertEquals(listOf("Older", "Newer", "Aardvark"), names(byName = false, descending = false))
        assertEquals(listOf("Newer", "Older", "Aardvark"), names(byName = false, descending = true))
        assertEquals(listOf("Aardvark", "Newer", "Older"), names(byName = true, descending = false))
        assertEquals(listOf("Older", "Newer", "Aardvark"), names(byName = true, descending = true))
    }
}
