package dev.nocturne.library.browse

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistNamesTest {
    @Test
    fun nothingChosenLeavesTagsAsTheyAre() {
        assertEquals("K/DA & Friends", splitArtists("K/DA & Friends", emptySet()))
        assertEquals(null, splitArtists(null, setOf("/")))
    }

    @Test
    fun chosenMarksSplitAndWhatWasSplitStaysSplit() {
        assertEquals("A;B;C", splitArtists("A/B;C", setOf("/")))
        assertEquals("A;B;C", splitArtists("A, B & C", setOf(",", "&")))
        assertEquals("A;B", splitArtists("A/ a /B", setOf("/")))
    }

    @Test
    fun featuringSplitsInOrOutOfBrackets() {
        val featuring = setOf(FEATURING)
        assertEquals("A;B", splitArtists("A feat. B", featuring))
        assertEquals("A;B", splitArtists("A (ft. B)", featuring))
        assertEquals("A;B", splitArtists("A [Featuring B]", featuring))
        assertEquals("Little Feat", splitArtists("Little Feat", featuring))
        assertEquals("Daft. Punk", splitArtists("Daft. Punk", featuring))
        assertEquals("Sunn O)));B", splitArtists("Sunn O))) feat. B", featuring))
        assertEquals("A;B (UK);C", splitArtists("A (feat. B (UK)) / C", featuring + "/"))
    }

    @Test
    fun aWordOnlySplitsWithSpaceAroundIt() {
        assertEquals("Lil Nas X", splitArtists("Lil Nas X", setOf("x")))
        assertEquals("A;B", splitArtists("A x B", setOf("x")))
        assertEquals("Alexisonfire", splitArtists("Alexisonfire", setOf("x")))
    }
}
