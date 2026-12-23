package dev.nocturne.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsDefaultsTest {
    @Test
    fun rgModeAppliesGainWithClippingPrevention() {
        val expected = "apply_gain_prevent_clip"
        assertEquals(expected, SettingsDefaults.REPLAY_GAIN_MODE)
    }
}
