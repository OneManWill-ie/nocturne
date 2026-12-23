package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogTest {
    private var nextId = 1L

    private fun track(
        path: String,
        album: String? = null,
        artist: String? = null,
        albumArtist: String? = null,
        number: Int? = null,
        genre: String? = null,
        modified: Long = 0,
        favorite: Boolean = false,
    ) = TrackEntity(
        id = nextId++,
        path = path,
        folder = path.substringBeforeLast('/'),
        title = path.substringAfterLast('/'),
        album = album,
        artist = artist,
        albumArtist = albumArtist,
        trackNumber = number,
        genre = genre,
        sizeBytes = 1,
        lastModifiedMs = modified,
        favorite = favorite,
        dateScannedMs = 0,
    )

    private fun catalog(vararg tracks: TrackEntity) = buildCatalog(tracks.toList(), "/music")

    @Test
    fun albumTracksFollowDiscAndTrackNumber() {
        val result =
            catalog(
                track("/music/a/x/a.opus", album = "X", artist = "A", number = 2),
                track("/music/a/x/b.opus", album = "X", artist = "A", number = 1),
            )
        assertEquals(listOf("b.opus", "a.opus"), result.albums.single().tracks.map { it.title })
        assertEquals("A", result.albums.single().detail)
    }

    @Test
    fun sameAlbumNameByDifferentArtistsStaysApart() {
        val result =
            catalog(
                track("/music/a/hits/1.opus", album = "Hits", artist = "A"),
                track("/music/b/hits/1.opus", album = "Hits", artist = "B"),
            )
        assertEquals(2, result.albums.size)
    }

    @Test
    fun albumArtistsFollowTheTagAndFallBackToTheAlbum() {
        val result =
            catalog(
                track("/music/a/x/1.opus", album = "X", artist = "A;Guest", albumArtist = "A"),
                // No album artist: the album's one lead, "various", or the song's own with no album.
                track("/music/b/y/1.opus", album = "Y", artist = "B;Guest"),
                track("/music/va/mix/1.opus", album = "Mix", artist = "C"),
                track("/music/va/mix/2.opus", album = "Mix", artist = "D"),
                track("/music/e/1.opus", artist = "E;F"),
            )

        assertEquals(listOf("A", "B", "E", "Various artists"), result.albumArtists.map { it.name })
        assertEquals(2, result.albumArtists.last().tracks.size)
    }

    @Test
    fun aCompilationFolderIsOneAlbum() {
        val result =
            catalog(
                track("/music/va/mix/1.opus", album = "Mix", artist = "A"),
                track("/music/va/mix/2.opus", album = "Mix", artist = "B"),
            )
        assertEquals("Various artists", result.albums.single().detail)
    }

    @Test
    fun multiValueArtistsAppearUnderEachName() {
        val result =
            catalog(
                track("/music/a/1.opus", artist = "Zed;amy"),
                track("/music/a/2.opus", artist = "Amy"),
            )
        assertEquals(listOf("amy", "Zed"), result.artists.map { it.name })
        assertEquals(2, result.artists.first().tracks.size)
    }

    @Test
    fun ratedListsSplitAtOneStar() {
        val result =
            catalog(
                track("/music/a/1.opus").copy(rating = 1),
                track("/music/a/2.opus").copy(rating = 3),
                track("/music/a/3.opus").copy(rating = 5),
                track("/music/a/4.opus"),
            )
        assertEquals(listOf("Top rated", "Low rated"), result.rated.map { it.name })
        assertEquals(listOf("3.opus", "2.opus"), result.rated.first().tracks.map { it.title })
    }

    @Test
    fun genresFoldersFavoritesAndRecency() {
        val result =
            catalog(
                track("/music/lossy/a/old/1.opus", album = "Old", genre = "Pop;Rock", modified = 1),
                track("/music/lossy/a/new/1.opus", album = "New", genre = "rock", modified = 9, favorite = true),
            )
        assertEquals(listOf("Pop", "Rock"), result.genres.map { it.name })
        assertEquals(listOf("New", "Old"), result.recentAlbums.map { it.name })
        assertEquals("lossy/a · 1 song", result.folders.first().detail)
        assertEquals(1, result.favorites.size)
    }
}
