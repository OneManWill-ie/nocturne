package dev.nocturne.playback.queue

import org.junit.Assert.assertEquals
import org.junit.Test

class TrimTest {
    private val ids = listOf(1L, 2L, 3L, 4L, 5L)
    private val odd = { id: Long -> id % 2L == 1L }

    @Test
    fun theCurrentSongKeepsItsPlaceAmongWhatIsLeft() {
        assertEquals(TrimmedQueue(listOf(1L, 3L, 5L), 1, true), trimmedQueue(ids, 2, odd))
    }

    @Test
    fun losingTheCurrentSongStartsFromTheTop() {
        assertEquals(TrimmedQueue(listOf(1L, 3L, 5L), 0, false), trimmedQueue(ids, 3, odd))
    }
}
