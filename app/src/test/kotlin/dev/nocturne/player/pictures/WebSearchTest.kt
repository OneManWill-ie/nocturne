package dev.nocturne.player.pictures

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WebSearchTest {
    private val artist = Subject("Fleetwood Mac", emptyList())

    @Test
    fun theSearchSaysWhatKindOfPictureIsWanted() {
        val template = "https://x/?q={q}"

        assertEquals("https://x/?q=Fleetwood+Mac+band+logo+png", searchAddress(template, artist, PictureKind.Logo))
        assertEquals("https://x/?q=Fleetwood+Mac+band", searchAddress(template, artist, PictureKind.Icon))
        val playlist = Subject("mix", emptyList(), File("mix.m3u"))
        assertEquals("https://x/?q=mix", searchAddress(template, playlist, PictureKind.Icon))
    }

    @Test
    fun anAddressThatCannotSearchIsPassedOver() {
        val usual = searchAddress(WEB_SEARCH, artist, PictureKind.Logo)

        assertEquals(usual, searchAddress("https://x/", artist, PictureKind.Logo))
        assertEquals(usual, searchAddress("file:///{q}", artist, PictureKind.Logo))
    }

    @Test
    fun aSearchIsRememberedForAnHour() {
        assertTrue(stillWanted(1_000, 1_000 + 59 * 60_000))
        assertFalse(stillWanted(1_000, 1_000 + 61 * 60_000))
        // A clock set back.
        assertFalse(stillWanted(5_000, 1_000))
    }
}
