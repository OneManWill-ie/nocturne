package dev.nocturne.player.art

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurTest {
    private val white = -1
    private val black = 0xFF000000.toInt()

    @Test
    fun aFlatImageIsUnchanged() {
        val flat = IntArray(16) { 0xFF336699.toInt() }
        assertArrayEquals(flat, boxBlur(flat, 4, 4, radius = 2))
    }

    @Test
    fun aBrightDotSpreadsToItsNeighbours() {
        val image = IntArray(25) { black }
        image[12] = white
        val result = boxBlur(image, 5, 5, radius = 1)
        assertTrue(result[12] and 0xFF < 0xFF)
        assertTrue(result[11] and 0xFF > 0)
        assertTrue(result[12] and 0xFF >= result[0] and 0xFF)
    }
}
