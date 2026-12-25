package dev.nocturne.playback.widget

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRemoteTest {
    @Test
    fun aSkipOnAConnectedPlayerIsNotHeld() {
        assertEquals(0L, holdMs(starting = false, fresh = false))
        assertTrue(holdMs(starting = true, fresh = false) > 0)
        assertTrue(holdMs(starting = false, fresh = true) > 0)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun onlyTheNewestOfWhatPiledUpIsDrawn() =
        runTest {
            val drawn = mutableListOf<Int>()
            val latest =
                Latest<Int>(this) {
                    drawn += it
                    delay(100)
                }

            latest.offer(1)
            runCurrent()
            latest.offer(2)
            latest.offer(3)
            latest.offer(4)
            latest.close()
            advanceUntilIdle()

            assertEquals(listOf(1, 4), drawn)
        }
}
