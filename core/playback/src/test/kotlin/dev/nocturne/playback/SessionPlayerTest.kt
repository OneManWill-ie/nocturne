package dev.nocturne.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPlayerTest {
    @Test
    fun `loading while meant to play is told as ready`() {
        assertEquals(Player.STATE_READY, shownState(Player.STATE_BUFFERING, meantToPlay = true))
        assertEquals(Player.STATE_BUFFERING, shownState(Player.STATE_BUFFERING, meantToPlay = false))
        assertEquals(Player.STATE_ENDED, shownState(Player.STATE_ENDED, meantToPlay = true))
        assertEquals(Player.STATE_IDLE, shownState(Player.STATE_IDLE, meantToPlay = true))
    }

    @Test
    fun `previous goes back a song unless set to restart`() {
        assertFalse(restartsSong(positionMs = 60_000, restarts = false, hasPrevious = true))
        assertTrue(restartsSong(positionMs = 60_000, restarts = true, hasPrevious = true))
        assertFalse(restartsSong(positionMs = 5_000, restarts = true, hasPrevious = true))
    }

    @Test
    fun `previous at the start of the queue starts the song again`() {
        assertTrue(restartsSong(positionMs = 1_000, restarts = false, hasPrevious = false))
    }

    @Test
    fun `a fade moves evenly and stops at its end`() {
        assertEquals(1f, fadeLevel(1f, 0f, 0, 400), 0.001f)
        assertEquals(0.75f, fadeLevel(1f, 0f, 100, 400), 0.001f)
        assertEquals(0f, fadeLevel(1f, 0f, 416, 400), 0.001f)
        assertEquals(0.25f, fadeLevel(0f, 0.5f, 50, 100), 0.001f)
    }
}
