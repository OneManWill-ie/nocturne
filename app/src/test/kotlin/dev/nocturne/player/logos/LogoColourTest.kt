package dev.nocturne.player.logos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoColourTest {
    private val clear = 0
    private val black = 0xff000000.toInt()
    private val white = 0xffffffff.toInt()
    private val red = 0xffe02020.toInt()

    private fun mostlyClear(mark: Int) = IntArray(100) { if (it < 30) mark else clear }

    @Test
    fun aBlackDrawingOnNothingIsDark() {
        assertTrue(darkOnClear(mostlyClear(black)))
    }

    @Test
    fun lightOrColouredDrawingsAreLeftAlone() {
        assertFalse(darkOnClear(mostlyClear(white)))
        assertFalse(darkOnClear(mostlyClear(red)))
    }

    @Test
    fun deepColoursStayTheirColourAndDarkGreysDoNot() {
        // Deep red and pure blue look as dim as dark grey, but aren't black.
        assertFalse(darkOnClear(mostlyClear(0xffad0d1f.toInt())))
        assertFalse(darkOnClear(mostlyClear(0xff7a0000.toInt())))
        assertFalse(darkOnClear(mostlyClear(0xff0000ff.toInt())))
        assertTrue(darkOnClear(mostlyClear(0xff2a2a2a.toInt())))
        assertTrue(darkOnClear(mostlyClear(0xff200808.toInt())))
    }

    @Test
    fun aPictureWithItsOwnBackgroundIsLeftAlone() {
        assertFalse(darkOnClear(IntArray(100) { black }))
        assertFalse(darkOnClear(IntArray(100) { clear }))
    }

    @Test
    fun aDrawingIsShadedAgainstWhicheverWayItLeans() {
        assertEquals(false, lightOnClear(mostlyClear(black)))
        assertEquals(true, lightOnClear(mostlyClear(white)))
        assertEquals(false, lightOnClear(mostlyClear(red)))
        // A picture with its own background needs nothing behind it.
        assertEquals(null, lightOnClear(IntArray(100) { black }))
        assertEquals(null, lightOnClear(IntArray(100) { clear }))
    }
}
