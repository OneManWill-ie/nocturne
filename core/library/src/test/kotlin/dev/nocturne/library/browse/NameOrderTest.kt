package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class NameOrderTest {
    @After
    fun off() {
        NameOrder.skipped = emptySet()
    }

    @Test
    fun onlyALeadingWordIsPassedOver() {
        NameOrder.skipped = NameOrder.words.toSet()
        assertEquals("Beatles", NameOrder.filed("The Beatles"))
        assertEquals("Cure", NameOrder.filed("  the Cure"))
        assertEquals("Perfect Circle", NameOrder.filed("A Perfect Circle"))
        assertEquals("Horse", NameOrder.filed("An Horse"))
        assertEquals("The", NameOrder.filed("The The"))
        assertEquals("Therapy?", NameOrder.filed("Therapy?"))
        assertEquals("A-ha", NameOrder.filed("A-ha"))
        assertEquals("The ", NameOrder.filed("The "))
        assertEquals("Over the Hills", NameOrder.filed("Over the Hills"))
    }

    @Test
    fun eachWordIsItsOwnChoice() {
        NameOrder.skipped = setOf("A")
        assertEquals("The Beatles", NameOrder.filed("The Beatles"))
        assertEquals("An Horse", NameOrder.filed("An Horse"))
        assertEquals("Day", NameOrder.filed("A Day"))
    }

    @Test
    fun theLibraryFilesUnderTheNextWordOnlyWhenAsked() {
        // In title order, as they come from the database.
        val tracks = listOf(track("Air", "Muse"), track("The Bends", "The Beatles"), track("Creep", "ABBA"))

        fun titles() = buildCatalog(tracks, "/").tracks.map { it.title }

        fun artists() = buildCatalog(tracks, "/").artists.map { it.name }

        assertEquals(listOf("Air", "The Bends", "Creep"), titles())
        assertEquals(listOf("ABBA", "Muse", "The Beatles"), artists())
        NameOrder.skipped = setOf("The")
        assertEquals(listOf("Air", "The Bends", "Creep"), titles())
        assertEquals(listOf("ABBA", "The Beatles", "Muse"), artists())
        val byArtist = sortTracks(buildCatalog(tracks, "/").tracks, SortOrder(SortKey.Artist))
        assertEquals(listOf("Creep", "The Bends", "Air"), byArtist.map { it.title })
    }

    private fun track(
        title: String,
        artist: String,
    ) = TrackEntity(
        path = "/$title",
        folder = "/",
        title = title,
        artist = artist,
        sizeBytes = 0L,
        lastModifiedMs = 0L,
        dateScannedMs = 0L,
    )
}
