package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SortingTest {
    private fun track(
        title: String,
        artist: String? = null,
        year: Int? = null,
        rating: Int = 0,
        added: Long = 0L,
        number: Int? = null,
    ) = TrackEntity(
        path = "/$title",
        folder = "/",
        title = title,
        artist = artist,
        album = artist?.let { "$it album" },
        trackNumber = number,
        year = year,
        rating = rating,
        sizeBytes = 0L,
        lastModifiedMs = added,
        dateScannedMs = 0L,
    )

    private val tracks =
        listOf(
            track("a", artist = "Zed", year = 2001, added = 1L, number = 2),
            track("b", rating = 3, added = 3L),
            track("c", artist = "amy", year = 1999, rating = 5, added = 2L),
            track("d", artist = "Zed", year = 2001, added = 4L, number = 1),
        )

    private fun titles(
        key: SortKey,
        reversed: Boolean = false,
    ) = sortTracks(tracks, SortOrder(key, reversed)).joinToString("") { it.title }

    @Test
    fun eachKeyRunsItsNaturalWayAndUntaggedSongsStayLast() {
        assertEquals("abcd", titles(SortKey.Name))
        assertEquals("dcba", titles(SortKey.Name, reversed = true))
        assertEquals("cdab", titles(SortKey.Artist))
        assertEquals("dacb", titles(SortKey.Artist, reversed = true))
        assertEquals("cdab", titles(SortKey.Year))
        assertEquals("dacb", titles(SortKey.Year, reversed = true))
        assertEquals("dbca", titles(SortKey.Added))
        assertEquals("cbad", titles(SortKey.Rating))
        assertEquals("bcad", titles(SortKey.Rating, reversed = true))
    }

    @Test
    fun aSecondKeySettlesWhatTheFirstLeavesLevel() {
        fun then(
            key: SortKey,
            next: SortKey,
            reversed: Boolean = false,
        ) = sortTracks(tracks, SortOrder(key, then = next, thenReversed = reversed)).joinToString("") { it.title }

        // a and d share artist and year; alone, the album's numbering puts d first.
        assertEquals("cadb", then(SortKey.Artist, SortKey.Name))
        assertEquals("cdab", then(SortKey.Artist, SortKey.Added))
        assertEquals("cadb", then(SortKey.Year, SortKey.Added, reversed = true))
        assertEquals("cbda", then(SortKey.Rating, SortKey.Name, reversed = true))
        assertEquals("cdab", then(SortKey.Artist, SortKey.Artist))
    }

    @Test
    fun groupsSortBySizeArtistAndNewestSong() {
        val small = TrackGroup("s", "A", "Zed", tracks.take(1))
        val big = TrackGroup("b", "B", "Amy", tracks.drop(1))
        val groups = listOf(small, big)

        assertEquals(listOf(big, small), sortGroups(groups, SortOrder(SortKey.Songs)))
        assertEquals(listOf(big, small), sortGroups(groups, SortOrder(SortKey.Artist)))
        assertEquals(listOf(big, small), sortGroups(groups, SortOrder(SortKey.Added)))
        assertEquals(groups, sortGroups(groups, SortOrder(SortKey.Name)))
    }

    @Test
    fun groupsSortByAllTheirSongsTogetherWithUnmeasuredOnesLast() {
        fun group(
            key: String,
            vararg lengths: Long?,
        ) = TrackGroup(key, key, "", lengths.map { track(key).copy(durationMs = it) })

        val short = group("short", 100L, 100L)
        val long = group("long", 150L, null, 200L)
        val unknown = group("unknown", null)
        val groups = listOf(long, short, unknown)

        assertEquals(listOf(short, long, unknown), sortGroups(groups, SortOrder(SortKey.Length)))
        assertEquals(listOf(long, short, unknown), sortGroups(groups, SortOrder(SortKey.Length, reversed = true)))
        assertEquals(350L, groupLength(long))
        assertEquals(null, groupLength(unknown))
    }

    @Test
    fun theSecondKeysOfferedBeginWithWhatHappensAnyway() {
        val songs = listOf(SortKey.Name, SortKey.Artist, SortKey.Album, SortKey.Year)

        fun after(
            key: SortKey,
            ownOrder: Boolean = false,
        ) = tieKeys(songs, key, songs = true, ownOrder = ownOrder)

        assertEquals(listOf(null, SortKey.Artist, SortKey.Album, SortKey.Year), after(SortKey.Name))
        // Album order is not one of the keys, so the title stays on offer beside it.
        assertEquals(listOf(null, SortKey.Name, SortKey.Album, SortKey.Year), after(SortKey.Artist))
        assertEquals(Usual.AlbumOrder, usualAfter(SortKey.Year, songs = true))
        assertEquals(Usual.TrackNumber, usualAfter(SortKey.Album, songs = true))
        // A page of albums falls back on their names.
        assertEquals(
            listOf(SortKey.Name, SortKey.Year),
            tieKeys(listOf(SortKey.Name, SortKey.Artist, SortKey.Year), SortKey.Artist, songs = false, ownOrder = false),
        )
        // A playlist's own order leaves nothing level, and isn't the title.
        assertEquals(emptyList<SortKey?>(), after(SortKey.Name, ownOrder = true))
        assertEquals(
            listOf(null, SortKey.Name, SortKey.Artist, SortKey.Album),
            after(SortKey.Year, ownOrder = true),
        )
    }
}
