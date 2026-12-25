package dev.nocturne.playback.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class QueueHistoryTest {
    private val first = QueueShot(listOf(1, 2, 3), 1, 500)
    private val album = QueueShot(listOf(7, 8), 0, 900)

    @Test
    fun undoGoesBackAndRedoComesForwardAgain() {
        val history = QueueHistory()
        history.record(first.copy(replaced = true))

        val back = history.undo(album)!!
        assertEquals(first.ids, back.ids)
        assertNull(album.keptRow(back))

        assertEquals(album.copy(replaced = true), history.redo(back))
        assertFalse(history.canRedo)
    }

    @Test
    fun aChangeAfterUndoingDropsTheRedo() {
        val history = QueueHistory()
        history.record(first)
        history.undo(album)
        history.record(first)

        assertFalse(history.canRedo)
    }

    @Test
    fun changesThatDidNothingArePassedOver() {
        val history = QueueHistory()
        history.record(first)
        history.record(album)

        assertEquals(first, history.undo(album))
    }

    @Test
    fun anEditLeavesThePlayingSongPlaying() {
        val shorter = QueueShot(listOf(1, 3), 1, 2000)

        assertEquals(2, shorter.keptRow(first))
    }

    @Test
    fun songsThatHaveGoneKeepThePlace() {
        assertEquals(QueueShot(listOf(2, 3), 0, 500), first.without { it == 1L })
    }

    @Test
    fun onlySoManyAreKept() {
        val history = QueueHistory(depth = 1)
        history.record(first)
        history.record(album)

        assertEquals(album, history.undo(first))
        assertNull(history.undo(album))
    }
}
