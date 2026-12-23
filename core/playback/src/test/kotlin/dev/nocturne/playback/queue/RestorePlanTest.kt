package dev.nocturne.playback.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestorePlanTest {
    private val saved = SavedQueue(listOf(1L, 2L, 3L, 2L), 2, RepeatMode.OFF, 5_000L)

    @Test
    fun intactLibraryRestoresExactly() {
        assertEquals(RestorePlan(saved.trackIds, 2, 5_000L), planRestore(saved, setOf(1L, 2L, 3L)))
    }

    @Test
    fun missingEarlierTrackShiftsTheCursorWithIt() {
        assertEquals(RestorePlan(listOf(2L, 3L, 2L), 1, 5_000L), planRestore(saved, setOf(2L, 3L)))
    }

    @Test
    fun missingCurrentTrackStartsTheNextFromTheTop() {
        assertEquals(RestorePlan(listOf(1L, 2L, 2L), 2, 0L), planRestore(saved, setOf(1L, 2L)))
    }

    @Test
    fun nothingLeftIsNull() {
        assertNull(planRestore(saved, emptySet()))
    }
}
