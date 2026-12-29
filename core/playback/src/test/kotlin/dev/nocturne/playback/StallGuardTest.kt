package dev.nocturne.playback

import androidx.media3.common.Player
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StallGuardTest {
    private var restarts = 0

    private fun TestScope.watch() = StallWatch(this) { restarts++ }

    private fun TestScope.pass(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun theNextSongIsNotOpenedAheadUnlessAsked() {
        assertFalse(PlaybackChoices().opensNext)
    }

    @Test
    fun onlyLoadingThatShouldBeHeardCounts() {
        val none = Player.PLAYBACK_SUPPRESSION_REASON_NONE
        assertTrue(waitsToPlay(true, Player.STATE_BUFFERING, none))
        assertFalse(waitsToPlay(false, Player.STATE_BUFFERING, none))
        assertFalse(waitsToPlay(true, Player.STATE_READY, none))
        assertFalse(waitsToPlay(true, Player.STATE_ENDED, none))
        assertFalse(
            waitsToPlay(true, Player.STATE_BUFFERING, Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS),
        )
    }

    @Test
    fun aSongStuckLoadingIsStartedAgain() =
        runTest {
            val watch = watch()
            watch.see("2", waits = true, playing = false)
            pass(STALLED_AFTER_MS - 1)
            assertEquals(0, restarts)
            // Further news of the same wait doesn't start the clock again.
            watch.see("2", waits = true, playing = false)
            pass(1)
            assertEquals(1, restarts)
        }

    @Test
    fun aLoadThatFinishesIsLeftAlone() =
        runTest {
            val watch = watch()
            watch.see("2", waits = true, playing = false)
            pass(STALLED_AFTER_MS / 2)
            watch.see("2", waits = false, playing = true)
            pass(STALLED_AFTER_MS)
            assertEquals(0, restarts)
        }

    @Test
    fun anotherSongGetsItsOwnTime() =
        runTest {
            val watch = watch()
            watch.see("2", waits = true, playing = false)
            pass(STALLED_AFTER_MS / 2)
            watch.see("3", waits = true, playing = false)
            pass(STALLED_AFTER_MS / 2)
            assertEquals(0, restarts)
            pass(STALLED_AFTER_MS / 2)
            assertEquals(1, restarts)
            watch.stop()
        }

    @Test
    fun oneSongIsNotStartedAgainForEver() =
        runTest {
            val watch = watch()
            repeat(STALL_RETRIES + 3) {
                // Starting again stops the player for a moment, then it loads once more.
                watch.see("2", waits = false, playing = false)
                watch.see("2", waits = true, playing = false)
                pass(STALLED_AFTER_MS)
            }
            assertEquals(STALL_RETRIES, restarts)
            // Once it has been heard, it may be rescued again.
            watch.see("2", waits = false, playing = true)
            watch.see("2", waits = true, playing = false)
            pass(STALLED_AFTER_MS)
            assertEquals(STALL_RETRIES + 1, restarts)
        }
}
