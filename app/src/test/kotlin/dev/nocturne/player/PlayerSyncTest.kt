package dev.nocturne.player

import androidx.media3.common.Player
import dev.nocturne.player.nowplaying.headingFor
import dev.nocturne.player.nowplaying.meantToPlay
import dev.nocturne.player.nowplaying.swipedTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSyncTest {
    @Test
    fun aSwipeToAnotherPagePlaysIt() {
        assertEquals(5, swipedTo(from = 4, page = 5, playing = 4, count = 10))
        // The song moved on under the finger: the finger still wins.
        assertEquals(3, swipedTo(from = 4, page = 3, playing = 5, count = 10))
    }

    @Test
    fun otherwiseThePlayingSongIsShown() {
        assertNull(swipedTo(from = null, page = 5, playing = 4, count = 10))
        assertNull(swipedTo(from = 4, page = 4, playing = 5, count = 10))
        assertNull(swipedTo(from = 4, page = 5, playing = 5, count = 10))
        assertNull(swipedTo(from = 9, page = 10, playing = 9, count = 10))
    }

    @Test
    fun aLetGoPagerIsReadFromTheWayItSetsOff() {
        assertEquals(5, headingFor(released = 4.1f, moved = 4.3f))
        // Dragged most of the way, then flicked back.
        assertEquals(4, headingFor(released = 4.7f, moved = 4.5f))
        assertEquals(3, headingFor(released = 3.9f, moved = 3.6f))
        // Arrived within the first look.
        assertEquals(5, headingFor(released = 4.8f, moved = 5.0f))
    }

    @Test
    fun loadingTheNextSongStillShowsPause() {
        val none = Player.PLAYBACK_SUPPRESSION_REASON_NONE
        assertTrue(meantToPlay(true, Player.STATE_BUFFERING, none))
        assertTrue(meantToPlay(true, Player.STATE_READY, none))
        assertFalse(meantToPlay(false, Player.STATE_READY, none))
        assertFalse(meantToPlay(true, Player.STATE_ENDED, none))
        assertFalse(meantToPlay(true, Player.STATE_IDLE, none))
        assertFalse(meantToPlay(true, Player.STATE_READY, Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS))
    }
}
