package dev.nocturne.player.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RateHoldTest {
    @Test
    fun askedWhileMovingAndALittleAfter() =
        runTest {
            var asked = false
            val hold = RateHold(this, LINGER) { asked = it }
            hold.during {
                assertTrue(asked)
                delay(MOVE)
            }
            advanceTimeBy(LINGER)
            assertTrue(asked)
            runCurrent()
            assertFalse(asked)
        }

    @Test
    fun aMoveBeforeItLetsGoStartsTheWaitAgain() =
        runTest {
            var asked = false
            val hold = RateHold(this, LINGER) { asked = it }
            hold.during { delay(MOVE) }
            advanceTimeBy(LINGER / 2)
            hold.during { delay(MOVE) }
            advanceTimeBy(LINGER - MOVE)
            assertTrue(asked)
        }

    @Test
    fun oneMoveEndingLeavesItForTheOther() =
        runTest {
            var asked = false
            val hold = RateHold(this, LINGER) { asked = it }
            launch { hold.during { delay(LINGER * 3) } }
            hold.during { delay(MOVE) }
            advanceTimeBy(LINGER * 2)
            assertTrue(asked)
        }

    private companion object {
        const val LINGER = 4000L
        const val MOVE = 300L
    }
}
