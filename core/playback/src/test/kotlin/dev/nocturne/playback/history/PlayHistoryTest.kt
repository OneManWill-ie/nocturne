package dev.nocturne.playback.history

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayHistoryTest {
    @Test
    fun aShareOfTheSongIsAPlayHoweverShort() {
        assertFalse(countsAsPlay(10_000, 4_999, 50))
        assertTrue(countsAsPlay(10_000, 5_000, 50))
        assertTrue(countsAsPlay(10_000, 9_000, 90))
    }

    @Test
    fun fourMinutesIsAlwaysEnoughAndAnUnknownLengthNever() {
        assertTrue(countsAsPlay(3_600_000, 240_000, 90))
        assertFalse(countsAsPlay(0, 240_000, 25))
    }
}
