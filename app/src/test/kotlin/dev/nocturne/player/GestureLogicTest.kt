package dev.nocturne.player

import dev.nocturne.player.queue.queueKeys
import dev.nocturne.player.ui.openAfterRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureLogicTest {
    private val fling = 1000f

    @Test
    fun aFlingBeatsTheDistanceTravelled() {
        assertTrue(openAfterRelease(0.05f, -2000f, wasOpen = false, fling))
        assertFalse(openAfterRelease(0.95f, 2000f, wasOpen = true, fling))
    }

    @Test
    fun aSlowDragNeedsAQuarterOfTheWay() {
        assertFalse(openAfterRelease(0.2f, 0f, wasOpen = false, fling))
        assertTrue(openAfterRelease(0.3f, 0f, wasOpen = false, fling))
        assertTrue(openAfterRelease(0.8f, 0f, wasOpen = true, fling))
        assertFalse(openAfterRelease(0.7f, 0f, wasOpen = true, fling))
    }

    @Test
    fun queueKeysStayUniqueWithRepeatedTracks() {
        assertEquals(listOf("1#0", "2#0", "1#1"), queueKeys(listOf("1", "2", "1")))
    }
}
