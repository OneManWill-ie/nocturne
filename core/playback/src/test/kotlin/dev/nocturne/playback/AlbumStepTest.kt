package dev.nocturne.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumStepTest {
    private val queue = listOf("a", "a", "a", "b", "b", "c")

    @Test
    fun forwardGoesToTheNextAlbumsFirstSong() {
        assertEquals(3, albumStep(queue, 0, forward = true))
        assertEquals(3, albumStep(queue, 2, forward = true))
        assertEquals(5, albumStep(queue, 4, forward = true))
    }

    @Test
    fun backGoesToTheStartOfThisAlbumThenTheOneBefore() {
        assertEquals(3, albumStep(queue, 4, forward = false))
        assertEquals(0, albumStep(queue, 3, forward = false))
        assertEquals(3, albumStep(queue, 5, forward = false))
    }

    @Test
    fun thereIsNothingPastEitherEnd() {
        assertNull(albumStep(queue, 5, forward = true))
        assertNull(albumStep(queue, 0, forward = false))
        assertNull(albumStep(emptyList(), 0, forward = true))
    }

    @Test
    fun anAlbumComingRoundAgainIsItsOwnRun() {
        val again = listOf("a", "b", "a", "a")
        assertEquals(2, albumStep(again, 1, forward = true))
        assertEquals(2, albumStep(again, 3, forward = false))
        assertEquals(1, albumStep(again, 2, forward = false))
    }
}
