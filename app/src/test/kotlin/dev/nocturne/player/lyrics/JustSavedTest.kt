package dev.nocturne.player.lyrics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JustSavedTest {
    private val saved = JustSaved().apply { saved("7", "/music/a.opus") }

    @Test
    fun canBeTakenBackWhileItsSongIsOn() {
        saved.nowOn("7")

        assertTrue(saved.holds("/music/a.opus"))
        assertFalse(saved.holds("/music/b.opus"))
    }

    @Test
    fun isSettledOnceAnotherSongComesOn() {
        saved.nowOn("8")
        saved.nowOn("7")

        assertFalse(saved.holds("/music/a.opus"))
    }

    @Test
    fun isSettledWhenTheQueueEmpties() {
        saved.nowOn(null)

        assertFalse(saved.holds("/music/a.opus"))
    }
}
