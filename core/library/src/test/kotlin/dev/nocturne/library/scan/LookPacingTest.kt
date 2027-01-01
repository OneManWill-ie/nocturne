package dev.nocturne.library.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class LookPacingTest {
    private val pacing = LookPacing(quietMs = 3_000, longestMs = 20_000, gapMs = 15_000)

    @Test
    fun aChangeIsLookedAtOnceItIsQuiet() {
        assertEquals(3_000L, pacing.heard(nowMs = 100_000, lastLookMs = null))
    }

    @Test
    fun changesThatGoOnArePutOffOnlySoLong() {
        pacing.heard(nowMs = 100_000, lastLookMs = null)

        assertEquals(3_000L, pacing.heard(nowMs = 110_000, lastLookMs = null))
        assertEquals(1_000L, pacing.heard(nowMs = 119_000, lastLookMs = null))
        assertEquals(0L, pacing.heard(nowMs = 125_000, lastLookMs = null))
    }

    @Test
    fun aLookIsNotRunStraightAfterAnother() {
        assertEquals(13_000L, pacing.heard(nowMs = 100_000, lastLookMs = 98_000))
    }

    @Test
    fun theNextChangeAfterALookStartsAfresh() {
        pacing.heard(nowMs = 100_000, lastLookMs = null)
        pacing.looking()

        assertEquals(3_000L, pacing.heard(nowMs = 200_000, lastLookMs = 100_000))
    }
}
