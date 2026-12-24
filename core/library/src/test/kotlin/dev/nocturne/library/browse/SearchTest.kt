package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun track(
        title: String,
        artist: String? = null,
        album: String? = null,
    ) = TrackEntity(
        path = "/$title",
        folder = "/",
        title = title,
        artist = artist,
        album = album,
        sizeBytes = 0L,
        lastModifiedMs = 0L,
        dateScannedMs = 0L,
    )

    private val tracks =
        listOf(
            track("A Halo Too Far", "Someone"),
            track("Crazy in Love", "Beyoncé;Jay-Z", "Dangerously in Love"),
            track("Halo", "Beyoncé", "I Am"),
            track("Thunderstruck", "AC/DC"),
        )

    private fun titles(query: String) = SearchIndex(tracks).find(query).songs.map { it.title }

    @Test
    fun accentsAndJoiningMarksDoNotMatter() {
        assertEquals(listOf("Crazy in Love", "Halo"), titles("beyonce"))
        assertEquals(listOf("Thunderstruck"), titles("acdc"))
        assertEquals(listOf("Thunderstruck"), titles("ac/dc"))
    }

    @Test
    fun everyWordHasToBeFoundSomewhere() {
        assertEquals(listOf("Halo"), titles("halo beyonce"))
        assertEquals(emptyList<String>(), titles("halo thunder"))
        assertEquals(emptyList<String>(), titles("   "))
    }

    @Test
    fun titlesStartingWithTheQueryComeFirst() {
        assertEquals(listOf("Halo", "A Halo Too Far"), titles("halo"))
    }

    @Test
    fun groupsNeedTheirNameToTakePart() {
        val album = TrackGroup("k", "I Am", "Beyoncé", listOf(tracks[2]))
        val artist = TrackGroup("b", "Beyoncé", "", listOf(tracks[2]))
        val index = SearchIndex(tracks, listOf(artist), listOf(album))

        assertEquals(listOf(artist), index.find("beyonce").artists)
        assertTrue(index.find("beyonce").albums.isEmpty())
        assertEquals(listOf(album), index.find("am beyonce").albums)
    }

    @Test
    fun aPatternIsTriedOnEachTagAsWritten() {
        val index = SearchIndex(tracks)

        val titles = { query: String -> index.matching(searchPattern(query)!!).songs.map { it.title } }

        assertEquals(listOf("Halo"), titles("^halo$"))
        assertEquals(listOf("Crazy in Love"), titles("^jay-z$"))
        assertEquals(listOf("Thunderstruck"), titles("ac/dc"))
        // A title that matches goes above a song found by another tag.
        assertEquals(listOf("Halo", "Crazy in Love"), titles("^ha|^beyonc"))
    }

    @Test
    fun anUnfinishedPatternIsNoPattern() {
        assertEquals(null, searchPattern("(halo"))
        assertEquals(null, searchPattern(""))
    }
}
