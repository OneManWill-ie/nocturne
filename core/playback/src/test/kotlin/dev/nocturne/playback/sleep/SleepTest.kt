package dev.nocturne.playback.sleep

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTest {
    @Test
    fun waitsThenStops() {
        val sleep = Sleep(deadline = 60_000)

        assertEquals(SleepStep.Wait, sleep.step(59_999))
        assertEquals(SleepStep.StopNow, sleep.step(60_000))
        assertEquals(1_000L, sleep.remainingMs(59_000))
        assertEquals(0L, sleep.remainingMs(61_000))
    }

    @Test
    fun canLetTheSongFinishOrStopAtItsEnd() {
        assertEquals(SleepStep.StopAfterSong, Sleep(60_000, finishSong = true).step(60_000))
        assertEquals(SleepStep.StopAfterSong, Sleep(deadline = null).step(0))
        assertEquals(null, Sleep(deadline = null).remainingMs(0))
    }

    @Test
    fun fadesOnlyNearAStopInMidSong() {
        val sleep = Sleep(60_000, fadeMs = 10_000)

        assertEquals(1f, sleep.volume(50_000), 0f)
        assertEquals(0.5f, sleep.volume(55_000), 0.001f)
        assertEquals(0f, sleep.volume(60_000), 0f)
        assertEquals(1f, Sleep(60_000, finishSong = true, fadeMs = 10_000).volume(59_000), 0f)
        assertEquals(1f, Sleep(deadline = null, fadeMs = 10_000).volume(59_000), 0f)
    }

    @Test
    fun looksOftenOnlyWhileFading() {
        val sleep = Sleep(60_000, fadeMs = 10_000)

        assertEquals(1_000L, sleep.waitMs(0))
        assertEquals(400L, sleep.waitMs(49_600))
        assertEquals(100L, sleep.waitMs(52_000))
    }
}
