package dev.nocturne.player.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinnedSongTest {
    /** Rows 10 to 14, 100 high, the list scrolled 30 into the first of them. */
    private val rows = (0..4).map { RowSpan(index = 10 + it, top = it * 100 - 30, bottom = it * 100 + 70) }
    private val seen = 0..420

    @Test
    fun aRowFarOffIsAboveOrBelow() {
        assertEquals(Gone.Above, goneFrom(3, rows, seen))
        assertEquals(Gone.Below, goneFrom(30, rows, seen))
    }

    @Test
    fun aRowWhollyShowingNeedsNoPin() {
        assertNull(goneFrom(11, rows, seen))
        assertNull(goneFrom(13, rows, seen))
    }

    @Test
    fun aRowCrossingAnEdgeIsPinnedAtOnce() {
        assertEquals(Gone.Above, goneFrom(10, rows, seen))
        // The last runs from 370 to 470 of 420.
        assertEquals(Gone.Below, goneFrom(14, rows, seen))
    }

    @Test
    fun aRowTouchingAnEdgeFromInsideStays() {
        val level = rows.map { RowSpan(it.index, it.top + 30, it.bottom + 30) }
        assertNull(goneFrom(10, level, 0..500))
        assertNull(goneFrom(14, level, 0..500))
        val onePast = level.map { RowSpan(it.index, it.top - 1, it.bottom - 1) }
        assertEquals(Gone.Above, goneFrom(10, onePast, 0..500))
        assertEquals(Gone.Below, goneFrom(14, level, 0..499))
    }

    @Test
    fun anEmptyListPinsNothing() {
        assertNull(goneFrom(0, emptyList(), seen))
    }
}
