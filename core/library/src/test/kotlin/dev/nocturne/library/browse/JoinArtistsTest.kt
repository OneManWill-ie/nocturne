package dev.nocturne.library.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JoinArtistsTest {
    @Test
    fun namesAreShownWithTheChosenMark() {
        assertEquals("Ed, Sam", joinArtists("Ed;Sam", ", "))
        assertEquals("Ed & Sam", joinArtists("Ed; Sam;", " & "))
        assertEquals("AC/DC", joinArtists("AC/DC", " & "))
    }

    @Test
    fun noNamesIsNothing() {
        assertNull(joinArtists(null, ", "))
        assertNull(joinArtists(" ; ", ", "))
    }
}
