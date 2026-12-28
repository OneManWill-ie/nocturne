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
    fun aRowMostlyShowingNeedsNoPin() {
        assertNull(goneFrom(10, rows, seen))
        assertNull(goneFrom(12, rows, seen))
    }

    @Test
    fun aRowMoreThanHalfOutCounts() {
        val scrolled = rows.map { RowSpan(it.index, it.top - 40, it.bottom - 40) }
        assertEquals(Gone.Above, goneFrom(10, scrolled, seen))
        // The last starts at 370 of 420 here, and at 400 once it has mostly gone.
        assertNull(goneFrom(14, rows, seen))
        val back = rows.map { RowSpan(it.index, it.top + 30, it.bottom + 30) }
        assertEquals(Gone.Below, goneFrom(14, back, 0..440))
    }

    @Test
    fun anEmptyListPinsNothing() {
        assertNull(goneFrom(0, emptyList(), seen))
    }
}
