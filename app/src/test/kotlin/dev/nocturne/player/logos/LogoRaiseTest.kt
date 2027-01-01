package dev.nocturne.player.logos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoRaiseTest {
    @Test
    fun aNarrowLogoClearsTheArrow() {
        assertTrue(clearsArrow(pageWidth = 400f, tall = 128f, aspect = 1f))
        assertTrue(clearsArrow(pageWidth = 400f, tall = 128f, aspect = 2.2f))
    }

    @Test
    fun aWideLogoWouldRunIntoIt() {
        assertFalse(clearsArrow(pageWidth = 400f, tall = 128f, aspect = 2.3f))
        assertFalse(clearsArrow(pageWidth = 400f, tall = 128f, aspect = 5f))
    }

    @Test
    fun onAWidePageEvenALongLogoHasRoom() {
        assertTrue(clearsArrow(pageWidth = 800f, tall = 80f, aspect = 5f))
    }

    @Test
    fun aSquarerLogoGrowsAsFarAsTheArrowAllows() {
        val large = logoHeight(pageWidth = 384f, usual = 128f, most = 180f, aspect = 1.17f)
        val largest = logoHeight(pageWidth = 384f, usual = 128f, most = 240f, aspect = 1.17f)

        assertEquals(180f, large, 0f)
        assertEquals(232f, largest, 0f)
        assertTrue(clearsArrow(pageWidth = 384f, tall = largest, aspect = 1.17f))
    }

    @Test
    fun theLargestGoesUnderTheArrowWhereThatGainsRoom() {
        // A logo the arrow holds to one size, whichever of the two bigger ones is asked for.
        val large = logoHeight(411f, usual = 128f, most = 180f, aspect = 550f / 300f)
        val largest = logoHeight(411f, usual = 128f, most = 240f, aspect = 550f / 300f, wholeWidth = true)

        assertEquals(163f, large, 0f)
        assertEquals(206f, largest, 0f)
        assertFalse(clearsArrow(pageWidth = 411f, tall = largest, aspect = 550f / 300f))
    }

    @Test
    fun theLargestStaysByTheArrowForASmallGain() {
        val largest = logoHeight(384f, usual = 128f, most = 240f, aspect = 1.17f, wholeWidth = true)

        assertEquals(232f, largest, 0f)
        assertTrue(clearsArrow(pageWidth = 384f, tall = largest, aspect = 1.17f))
    }

    @Test
    fun aWideLogoKeepsItsUsualHeight() {
        assertEquals(128f, logoHeight(pageWidth = 384f, usual = 128f, most = 240f, aspect = 6f), 0f)
    }

    @Test
    fun nothingIsCutWhileTheHeaderIsWellDownThePage() {
        assertEquals(0, cutUnderArrow(arrow = 100, headerBottom = 500))
        assertEquals(0, cutUnderArrow(arrow = 100, headerBottom = 200))
    }

    @Test
    fun theCutComesDownAsTheHeaderLeaves() {
        assertEquals(50, cutUnderArrow(arrow = 100, headerBottom = 150))
        assertEquals(100, cutUnderArrow(arrow = 100, headerBottom = 100))
        assertEquals(100, cutUnderArrow(arrow = 100, headerBottom = 10))
        assertEquals(100, cutUnderArrow(arrow = 100, headerBottom = null))
    }
}
