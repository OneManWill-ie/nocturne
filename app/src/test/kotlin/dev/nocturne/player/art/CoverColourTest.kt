package dev.nocturne.player.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverColourTest {
    private val red = 0xFFC01010.toInt()
    private val blue = 0xFF1020C0.toInt()
    private val grey = 0xFF808080.toInt()

    private fun channels(colour: Int) = Triple(colour shr 16 and 0xFF, colour shr 8 and 0xFF, colour and 0xFF)

    @Test
    fun theCommonestColourWinsAndIsBrightened() {
        val (r, g, b) = channels(coverColour(IntArray(100) { if (it < 70) blue else red })!!)

        assertEquals(242, b)
        assertTrue(r < b && g < b)
    }

    @Test
    fun redStaysRed() {
        val (r, g, b) = channels(coverColour(IntArray(10) { red })!!)

        assertEquals(242, r)
        assertEquals(g, b)
    }

    @Test
    fun aGreyOrBlackCoverHasNone() {
        assertNull(coverColour(IntArray(100) { grey }))
        assertNull(coverColour(IntArray(100) { 0xFF000000.toInt() }))
        assertNull(coverColour(IntArray(100) { if (it == 0) red else grey }))
    }
}
