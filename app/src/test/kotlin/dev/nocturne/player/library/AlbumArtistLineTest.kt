package dev.nocturne.player.library

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumArtistLineTest {
    private fun song(artist: String) =
        TrackEntity(
            path = "a.flac",
            folder = "",
            title = "Song",
            artist = artist,
            albumArtist = "The Band",
            sizeBytes = 1,
            lastModifiedMs = 1,
            dateScannedMs = 1,
        )

    private val of = { name: String -> "(of Side Lot)".takeIf { name == "Kit Park" || name == "The Band" } }

    @Test
    fun theBandIsNamedAfterAGuestWhetherOrNotTheAlbumArtistIsHidden() {
        val both = song("The Band;Kit Park")
        assertEquals("The Band, Kit Park (of Side Lot)", albumArtistUnder(false, both, "The Band", of))
        assertEquals("Kit Park (of Side Lot)", albumArtistUnder(true, both, "The Band", of))
    }

    @Test
    fun guestsFromOneBandAreNamedTogether() {
        val side = { name: String -> "(of Side Lot)".takeIf { name != "The Band" } }
        val song = song("Guest;The Band;Kit Park;Sam Lee")
        assertEquals("Guest, Kit Park and Sam Lee (all of Side Lot)", albumArtistUnder(true, song, "The Band", side))
        val two = song("The Band;Kit Park;Sam Lee")
        assertEquals("The Band, Kit Park and Sam Lee (both of Side Lot)", albumArtistUnder(false, two, "The Band", side))
    }

    @Test
    fun theAlbumArtistAloneStillHasNoLine() {
        assertNull(albumArtistUnder(false, song("The Band"), "The Band", of))
        assertNull(albumArtistUnder(true, song("The Band"), "The Band", of))
    }
}
