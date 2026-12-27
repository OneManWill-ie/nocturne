package dev.nocturne.player.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressPaceTest {
    @Test
    fun aShortSongIsReadOftenEnoughToMoveAPixelAtATime() {
        assertEquals(20L, pollEvery(durationMs = 20_000, widthPx = 1000))
    }

    @Test
    fun aLongSongIsReadNoLessOftenThanTheReadouts() {
        assertEquals(250L, pollEvery(durationMs = 600_000, widthPx = 1000))
    }

    @Test
    fun itNeverAsksForMoreThanAFrame() {
        assertEquals(16L, pollEvery(durationMs = 2_000, widthPx = 1000))
    }

    @Test
    fun withNoBarOrNoLengthTheUsualPaceDoes() {
        assertEquals(250L, pollEvery(durationMs = 20_000, widthPx = 0))
        assertEquals(250L, pollEvery(durationMs = 0, widthPx = 1000))
    }
}
