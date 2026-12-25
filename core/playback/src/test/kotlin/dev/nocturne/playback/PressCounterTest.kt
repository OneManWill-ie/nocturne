package dev.nocturne.playback

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PressCounterTest {
    @Test
    fun `presses close together are counted as one run`() =
        runTest {
            val runs = mutableListOf<Int>()
            val counter = PressCounter(this) { runs.add(it) }
            counter.press()
            advanceTimeBy(300)
            counter.press()
            advanceUntilIdle()
            assertEquals(listOf(2), runs)
        }

    @Test
    fun `presses far apart are separate`() =
        runTest {
            val runs = mutableListOf<Int>()
            val counter = PressCounter(this) { runs.add(it) }
            counter.press()
            advanceTimeBy(600)
            counter.press()
            advanceUntilIdle()
            assertEquals(listOf(1, 1), runs)
        }

    @Test
    fun `a third press acts without waiting`() =
        runTest {
            val runs = mutableListOf<Int>()
            val counter = PressCounter(this) { runs.add(it) }
            repeat(3) { counter.press() }
            assertEquals(listOf(3), runs)
        }
}
