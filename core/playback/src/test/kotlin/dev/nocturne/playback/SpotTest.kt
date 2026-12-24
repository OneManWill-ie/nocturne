package dev.nocturne.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class SpotTest {
    private val length = { index: Int -> if (index == 2) 0L else 10_000L }

    @Test
    fun windsWithinASong() {
        assertEquals(Spot(1, 7_000), wound(Spot(1, 5_000), 2_000, 2, 0, length))
        assertEquals(Spot(1, 3_000), wound(Spot(1, 5_000), -2_000, 2, 0, length))
    }

    @Test
    fun carriesAcrossBothEnds() {
        assertEquals(Spot(2, 1_000), wound(Spot(1, 9_000), 2_000, 2, 0, length))
        assertEquals(Spot(0, 9_000), wound(Spot(1, 1_000), -2_000, 2, 0, length))
    }

    @Test
    fun stopsAtTheEndsOfTheQueue() {
        assertEquals(Spot(0, 0), wound(Spot(0, 1_000), -2_000, 1, null, length))
        assertEquals(Spot(1, 10_000), wound(Spot(1, 9_000), 2_000, null, 0, length))
    }

    @Test
    fun anUnknownLengthDoesNotHoldItBack() {
        assertEquals(Spot(2, 12_000), wound(Spot(2, 10_000), 2_000, 3, 1, length))
        assertEquals(Spot(2, 0), wound(Spot(3, 1_000), -2_000, null, 2, length))
    }
}
