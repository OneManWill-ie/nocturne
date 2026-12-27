package dev.nocturne.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueTidyTest {
    @Test
    fun onlySongsThatWereThereAndAreNoLongerCountAsGone() {
        val departures = Departures()

        assertEquals(emptySet<String>(), departures.see(setOf("a", "b")))
        // "c" arriving is not news; "b" leaving is.
        assertEquals(setOf("b"), departures.see(setOf("a", "c")))
        assertEquals(setOf("a", "b"), departures.see(setOf("c")))
    }

    @Test
    fun aSongThatComesBackIsNoLongerGone() {
        val departures = Departures()
        departures.see(setOf("a"))
        departures.see(emptySet())

        assertEquals(emptySet<String>(), departures.see(setOf("a")))
    }

    @Test
    fun goneSongsAreDroppedLastFirstWhereverTheyAre() {
        val queue = listOf("a", "b", null, "a", "c")

        assertEquals(listOf(3, 0), placesToDrop(queue, setOf("a"), playing = null))
    }

    @Test
    fun theSongBeingPlayedIsLeftToFinish() {
        assertEquals(listOf(2), placesToDrop(listOf("a", "b", "a"), setOf("a"), playing = 0))
    }
}
