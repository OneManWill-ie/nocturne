package dev.nocturne.player.nowplaying

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class SleepDialTest {
    @Test
    fun anglesRunClockwiseFromTheTop() {
        assertEquals(0f, angleOf(Offset(0f, -1f)), 0.01f)
        assertEquals(90f, angleOf(Offset(1f, 0f)), 0.01f)
        assertEquals(270f, angleOf(Offset(-1f, 0f)), 0.01f)
    }

    @Test
    fun turningPastTheTopCarriesOnCounting() {
        assertEquals(62f, woundOn(58f, 348f, 12f), 0.01f)
        assertEquals(58f, woundOn(62f, 12f, 348f), 0.01f)
    }

    @Test
    fun theTimeStaysInRange() {
        assertEquals(1f, woundOn(2f, 90f, 0f), 0.01f)
        assertEquals(MOST_DIAL_MINUTES, woundOn(239f, 0f, 90f), 0.01f)
    }

    @Test
    fun aTapStaysInTheSameHour() {
        assertEquals(15, tappedAt(45, 90f))
        assertEquals(135, tappedAt(133, 90f))
        assertEquals(60, tappedAt(5, 0f))
    }
}
