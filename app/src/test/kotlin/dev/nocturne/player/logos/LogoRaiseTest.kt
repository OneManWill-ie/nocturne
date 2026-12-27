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
