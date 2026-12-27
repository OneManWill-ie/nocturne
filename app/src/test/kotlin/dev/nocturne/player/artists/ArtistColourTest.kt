package dev.nocturne.player.artists

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistColourTest {
    @Test
    fun aTypedColourIsSixHexDigits() {
        assertEquals(0xFF26549A.toInt(), hexColour("#26549A"))
        assertEquals(0xFFABCDEF.toInt(), hexColour("  abcdef "))
        for (wrong in listOf("", "#", "#123", "#12345G", "#1234567", "-12345", "blue")) assertNull(wrong, hexColour(wrong))
    }

    @Test
    fun aLightLogoStandsOutFromDeepColoursButNotTheLightOne() {
        for (tint in PageTint.entries) {
            assertEquals(tint.name, tint != PageTint.Light, colourSuitsLogo(tint.colour, light = true))
        }
    }

    @Test
    fun aDarkLogoNeedsTheLightColour() {
        assertTrue(colourSuitsLogo(PageTint.Light.colour, light = false))
        assertFalse(colourSuitsLogo(PageTint.Blue.colour, light = false))
        assertFalse(colourSuitsLogo(PageTint.Black.colour, light = false))
    }

    @Test
    fun aLogoWithItsOwnBackgroundSuitsAnything() {
        assertTrue(colourSuitsLogo(PageTint.Black.colour, light = null))
    }
}
