package dev.nocturne.playback

import dev.nocturne.playback.wake.isBluetoothOutput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueuePlaceTest {
    @Test
    fun countsFromOne() {
        assertEquals(1 to 40, queuePlace(0, 40))
        assertEquals(40 to 40, queuePlace(39, 40))
    }

    @Test
    fun saysNothingOutsideTheQueue() {
        assertNull(queuePlace(0, 0))
        assertNull(queuePlace(-1, 3))
        assertNull(queuePlace(3, 3))
    }

    @Test
    fun onlyBluetoothOutputsCountAsTheCar() {
        assertTrue(isBluetoothOutput(8)) // A2DP
        assertTrue(isBluetoothOutput(26)) // BLE headset
        assertTrue(isBluetoothOutput(27)) // BLE speaker
        assertFalse(isBluetoothOutput(2)) // the phone's own speaker
        assertFalse(isBluetoothOutput(3)) // a wired headset
    }
}
