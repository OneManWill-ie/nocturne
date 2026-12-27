package dev.nocturne.player.logos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoBackingTest {
    private val clear = 0
    private val black = 0xff000000.toInt()
    private val white = 0xffffffff.toInt()
    private val green = 0xff1e5a3c.toInt()

    /** A drawing on nothing, in these colours in these amounts. */
    private fun drawing(vararg parts: Pair<Int, Int>): Ink {
        val drawn = parts.flatMap { (colour, amount) -> List(amount) { colour } }
        return inkOf((drawn + List(200 - drawn.size) { clear }).toIntArray())!!
    }

    private fun red(argb: Int) = (argb shr 16) and 0xff

    private fun greenOf(argb: Int) = (argb shr 8) and 0xff

    @Test
    fun countsWhatWouldVanishAndFindsTheMainColour() {
        val logo = drawing(black to 25, green to 75)
        assertEquals(0.25, logo.nearBlack, 0.001)
        assertEquals(150f, logo.hue!!, 1f)
        assertNull(drawing(black to 50, white to 50).hue)
    }

    @Test
    fun aDimColouredLogoWithOutlinesStaysOnDark() {
        val logo = drawing(black to 40, green to 40, white to 20)
        assertEquals(LIGHT_WASH, washBehind(LogoBacking.Brightness, logo))
        assertEquals(DARK_WASH, washBehind(LogoBacking.Dark, logo))
    }

    @Test
    fun aBlackLogoGetsALightShadeWhicheverIsChosen() {
        val logo = drawing(black to 90, white to 10)
        assertEquals(LIGHT_WASH, washBehind(LogoBacking.Dark, logo))
        assertEquals(LIGHT_WASH, washBehind(LogoBacking.Tinted, logo))
    }

    @Test
    fun theLogosColourIsADeepShade() {
        val colour = colourFrom(drawing(green to 100))!!
        assertTrue(greenOf(colour) > red(colour))
        assertTrue(greenOf(colour) < 0x60)
        assertNull(colourFrom(drawing(black to 50, white to 50)))
    }

    @Test
    fun aMostlyBlackLogoSuggestsAPaleShade() {
        assertTrue(greenOf(colourFrom(drawing(black to 60, green to 40))!!) > 0xC0)
    }

    @Test
    fun aColouredPageNeedsNothingMoreUnlessTheLogoIsLostOnIt() {
        val dim = drawing(black to 40, green to 60)
        assertNull(washBehind(LogoBacking.Tinted, dim, coloured = true))
        assertEquals(LIGHT_WASH, washBehind(LogoBacking.Tinted, drawing(black to 100), coloured = true))
        for (backing in LogoBacking.entries) assertNull(washBehind(backing, dim, coloured = true, suits = true))
    }

    @Test
    fun onlyDarkerLogosGlow() {
        assertTrue(needsGlow(LogoBacking.Glow, drawing(black to 60, white to 40)))
        assertFalse(needsGlow(LogoBacking.Glow, drawing(white to 100)))
        assertFalse(needsGlow(LogoBacking.Dark, drawing(black to 100)))
        assertNull(washBehind(LogoBacking.Glow, drawing(black to 100)))
    }
}
