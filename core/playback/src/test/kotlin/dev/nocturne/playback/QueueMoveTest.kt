package dev.nocturne.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueMoveTest {
    private val queue = listOf("a", "b", "c", "d", "e")

    private fun moved(
        rows: IntRange,
        newIndex: Int,
    ): List<String> {
        val block = queue.slice(rows)
        val rest = queue.filterIndexed { i, _ -> i !in rows }
        return rest.take(newIndex) + block + rest.drop(newIndex)
    }

    @Test
    fun everyMoveLeavesTheOrderOfMovingThatOneRow() {
        for (from in queue.indices) {
            for (to in queue.indices) {
                for (current in queue.indices) {
                    val (rows, newIndex) = queueMove(from, to, current)
                    assertEquals("$from to $to, playing $current", moved(from..from, to), moved(rows, newIndex))
                }
            }
        }
    }

    @Test
    fun aRowFromAboveLandingOnThePlayingOneCarriesThePlayingOneUp() {
        // The playing song has to be among the rows moved, for its index to be followed.
        assertEquals(2..3 to 1, queueMove(from = 1, to = 3, current = 3))
    }

    @Test
    fun otherMovesAreLeftAsTheyAre() {
        assertEquals(3..3 to 1, queueMove(from = 3, to = 1, current = 1))
        assertEquals(1..1 to 4, queueMove(from = 1, to = 4, current = 2))
        assertEquals(2..2 to 4, queueMove(from = 2, to = 4, current = 2))
    }
}
