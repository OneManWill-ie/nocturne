package dev.nocturne.player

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
    fun aPictureWithItsOwnBackgroundIsLeftAlone() {
        assertFalse(darkOnClear(IntArray(100) { black }))
        assertFalse(darkOnClear(IntArray(100) { clear }))
    }
}
