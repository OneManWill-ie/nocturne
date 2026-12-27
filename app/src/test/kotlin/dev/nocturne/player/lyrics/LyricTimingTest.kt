package dev.nocturne.player.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricTimingTest {
    @Test
    fun timingIsSaidAsSoonerOrLater() {
        assertEquals("As written", timingLabel(0))
        assertTrue(timingLabel(250).endsWith("25 s later"))
        assertTrue(timingLabel(-1500).endsWith("50 s sooner"))
    }
}
