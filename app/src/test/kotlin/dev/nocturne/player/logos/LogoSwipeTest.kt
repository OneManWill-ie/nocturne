package dev.nocturne.player.logos

import org.junit.Assert.assertEquals
import org.junit.Test

class LogoSwipeTest {
    @Test
    fun aPageAtRestIsAllOneLogo() {
        assertEquals(Blend(1, 2, 0f), blendOf(page = 1501, offset = 0f, count = 3))
        assertEquals(20f, blendOf(1501, 0f, 3).of(listOf(10f, 20f, 30f)))
    }

    @Test
    fun aSwipeEitherWayBlendsWithTheNeighbourItHeadsFor() {
        assertEquals(Blend(1, 2, 0.25f), blendOf(page = 1501, offset = 0.25f, count = 3))
        // Back towards the one before, past the first and round to the last.
        assertEquals(Blend(2, 0, 0.75f), blendOf(page = 1500, offset = -0.25f, count = 3))
        assertEquals(15f, blendOf(1500, -0.5f, 2).of(listOf(10f, 20f)))
    }

    @Test
    fun turningToAChosenLogoGoesTheShortWay() {
        assertEquals(1, turnsTo(from = 0, to = 1, count = 3))
        assertEquals(-1, turnsTo(from = 0, to = 2, count = 3))
        assertEquals(1, turnsTo(from = 2, to = 0, count = 3))
        assertEquals(0, turnsTo(from = 1, to = 1, count = 2))
        assertEquals(1, turnsTo(from = 1, to = 0, count = 2))
    }

    @Test
    fun aListPartWayDownStillKeepsItsRowsFromUnderTheArrow() {
        // All the way down there is nothing to cut: the list starts under the arrow.
        assertEquals(0, listCut(arrow = 100, headerBottom = null, down = 100))
        assertEquals(100, listCut(arrow = 100, headerBottom = null, down = 0))
        assertEquals(60, listCut(arrow = 100, headerBottom = null, down = 40))
        assertEquals(0, listCut(arrow = 100, headerBottom = 500, down = 40))
    }
}
