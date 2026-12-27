package dev.nocturne.player.logos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoShapeTest {
    private val ink = 0xFF000000.toInt()
    private val faint = 0x08000000

    private fun picture(
        width: Int,
        height: Int,
        drawn: Map<Pair<Int, Int>, Int>,
    ) = IntArray(width * height) { drawn[it % width to it / width] ?: 0 }

    @Test
    fun theClearBorderIsCutOff() {
        val pixels = picture(6, 5, mapOf((2 to 1) to ink, (4 to 3) to ink))
        assertEquals(Bounds(2, 1, 3, 3), drawnBounds(pixels, 6))
    }

    @Test
    fun barelyThereDoesNotCountAsDrawn() {
        val pixels = picture(4, 4, mapOf((0 to 0) to faint, (1 to 2) to ink))
        assertEquals(Bounds(1, 2, 1, 1), drawnBounds(pixels, 4))
    }

    @Test
    fun nothingToCutOrNothingThereIsLeftAlone() {
        assertNull(drawnBounds(IntArray(9) { ink }, 3))
        assertNull(drawnBounds(IntArray(9), 3))
    }

    @Test
    fun onlyAVeryWideLogoCountsAsLong() {
        assertFalse(isLongLogo(1f))
        assertFalse(isLongLogo(3.6f))
        assertTrue(isLongLogo(11f))
    }
}
