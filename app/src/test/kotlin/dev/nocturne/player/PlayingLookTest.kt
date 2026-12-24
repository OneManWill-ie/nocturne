package dev.nocturne.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayingLookTest {
    @Test
    fun aBarStaysBetweenAQuarterAndTheFullHeight() {
        for (bar in 0..2) {
            for (step in 0..100) assertTrue(barHeight(step / 100f, bar) in 0.25f..1f)
        }
    }

    @Test
    fun theCycleJoinsUp() {
        for (bar in 0..2) assertEquals(barHeight(0f, bar), barHeight(1f, bar), 0.001f)
    }

    @Test
    fun stoppedBarsAreStillUneven() {
        assertEquals(3, (0..2).map { barHeight(0f, it) }.distinct().size)
    }
}
