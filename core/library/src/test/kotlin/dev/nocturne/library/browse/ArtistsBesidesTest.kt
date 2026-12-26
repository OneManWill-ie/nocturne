package dev.nocturne.library.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtistsBesidesTest {
    private val band = listOf("In Hearts Wake")

    @Test
    fun theAlbumsOwnArtistIsLeftOut() {
        assertEquals("Winston McCall", artistsBesides("In Hearts Wake;Winston McCall", band))
        assertEquals("A;B", artistsBesides("A;in hearts wake;B", band))
    }

    @Test
    fun nothingIsLeftWhenItIsTheOnlyOne() {
        assertNull(artistsBesides("In Hearts Wake", band))
        assertNull(artistsBesides(null, band))
    }

    @Test
    fun othersStandAsTheyAre() {
        assertEquals("Someone", artistsBesides("Someone", band))
    }
}
