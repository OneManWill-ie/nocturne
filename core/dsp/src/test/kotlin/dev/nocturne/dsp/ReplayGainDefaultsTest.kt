package dev.nocturne.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayGainDefaultsTest {
    @Test
    fun preampDefaultsToZero() {
        val expected = 0.0f
        assertEquals(expected, ReplayGainDefaults.DEFAULT_PREAMP_DB)
    }

    @Test
    fun clippingPreventionIsDefaultOn() {
        assertTrue(ReplayGainDefaults.MODE_PREVENT_CLIPPING)
    }
}
