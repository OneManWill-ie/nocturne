package dev.nocturne.playback.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.random.Random

class ShuffleOrderTest {
    private val ids = (1L..20L).toList()

    @Test
    fun upcomingShuffleLeavesPlayedAndCurrentAlone() {
        val result = shuffledOrder(ids, 4, wholeQueue = false, Random(1))
        assertEquals(ids.take(5), result.take(5))
        assertEquals(ids.drop(5).toSet(), result.drop(5).toSet())
        assertNotEquals(ids, result)
    }

    @Test
    fun wholeShuffleKeepsOnlyTheCurrentRowInPlace() {
        val result = shuffledOrder(ids, 4, wholeQueue = true, Random(1))
        assertEquals(5L, result[4])
        assertEquals(ids, result.sorted())
        assertNotEquals(ids.take(4), result.take(4))
    }
}
