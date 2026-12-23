package dev.nocturne.playback.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Op vectors per spec-queue §5 — the VoiceMeeter emulator-vector style:
 * operation sequences with the full expected state after every step.
 * Expected values are hand-computed from the spec, never from the engine.
 */
class QueueEngineVectorTest {
    private fun engine(
        vararg ids: Long,
        index: Int = -1,
    ): QueueEngine = QueueEngine(PlaybackState(ids.map(::QueueItem), index))

    private fun PlaybackState.ids(): List<Long> = queue.map(QueueItem::trackId)

    // -- spec-queue §5 walkthrough: Play -> Enqueue x2 -> PlayNext -> Skip ->
    //    ShuffleUpcoming -> restore (involution) --------------------------------

    @Test
    fun walkthroughVector() {
        val e = QueueEngine()

        e.play(listOf(A, B, C))
        assertEquals(listOf(A, B, C), e.state.ids())
        assertEquals(0, e.state.currentIndex)

        e.enqueue(listOf(D))
        assertEquals(listOf(A, B, C, D), e.state.ids())
        e.enqueue(listOf(E))
        assertEquals(listOf(A, B, C, D, E), e.state.ids())

        e.playNext(listOf(X))
        assertEquals(listOf(A, X, B, C, D, E), e.state.ids())
        assertEquals(0, e.state.currentIndex) // insert after current never shifts it

        e.jumpTo(1)
        assertEquals(1, e.state.currentIndex)

        e.shuffleUpcoming(Random(SEED))
        assertEquals(X, e.state.queue[e.state.currentIndex].trackId) // current row untouched
        assertEquals(
            setOf(B, C, D, E),
            e.state.queue.subList(e.state.currentIndex + 1, e.state.queue.size)
                .map(QueueItem::trackId).toSet(),
        )

        e.restorePreviousQueue()
        assertEquals(0, e.state.queue.size) // the initial empty state
        assertEquals(-1, e.state.currentIndex)

        e.restorePreviousQueue()
        assertEquals(X, e.state.queue[1].trackId) // involution: back to the played state
    }

    // -- properties ------------------------------------------------------------

    @Test
    fun drainVisitsEveryItemExactlyOnce() {
        val e = engine(A, B, C, D, index = 0)
        val visited = mutableSetOf<Long>()
        repeat(e.state.queue.size) { step ->
            e.moveToIndex(step)
            visited.add(e.state.current!!.trackId)
        }
        assertEquals(setOf(A, B, C, D), visited)
    }

    @Test
    fun neitherShuffleMovesTheCurrentRow() {
        val e = engine(A, B, C, D, E, index = 2)

        e.shuffleUpcoming(Random(SEED))
        assertEquals(C, e.state.queue[e.state.currentIndex].trackId)
        assertEquals(2, e.state.currentIndex)

        e.shuffleAll(Random(SEED))
        assertEquals(C, e.state.queue[2].trackId) // current item keeps its position
        assertEquals(2, e.state.currentIndex)
        assertEquals(setOf(A, B, D, E), e.state.queue.minusElement(e.state.queue[2]).map(QueueItem::trackId).toSet())
    }

    // -- inserts ---------------------------------------------------------------

    @Test
    fun playNextIsFifoAmongTheAddedItems() {
        val e = engine(A, index = 0)
        e.playNext(listOf(B, C))
        assertEquals(listOf(A, B, C), e.state.ids()) // B (first selected) plays before C
        e.playNext(listOf(D, E))
        assertEquals(listOf(A, D, E, B, C), e.state.ids())
    }

    @Test
    fun playStashesAndClampsStartIndex() {
        val e = engine(A, B, index = 1)
        e.play(listOf(C, D), startIndex = 99)
        assertEquals(listOf(C, D), e.state.ids())
        assertEquals(1, e.state.currentIndex) // clamped to last index
        e.restorePreviousQueue()
        assertEquals(listOf(A, B), e.state.ids())
        assertEquals(1, e.state.currentIndex)
    }

    // -- removal ---------------------------------------------------------------

    @Test
    fun removeBeforeCurrentShiftsIndex() {
        val e = engine(A, B, C, index = 2)
        e.removeAt(0)
        assertEquals(listOf(B, C), e.state.ids())
        assertEquals(1, e.state.currentIndex)
    }

    @Test
    fun removeCurrentLetsNextSlideIntoPlace() {
        val e = engine(A, B, C, index = 1)
        e.removeAt(1)
        assertEquals(listOf(A, C), e.state.ids())
        assertEquals(1, e.state.currentIndex) // C slid into B's place
    }

    @Test
    fun removeCurrentWhenLastClampsIndex() {
        val e = engine(A, B, C, index = 2)
        e.removeAt(2)
        assertEquals(listOf(A, B), e.state.ids())
        assertEquals(1, e.state.currentIndex)
    }

    @Test
    fun removeOnlyItemEmptiesTheQueue() {
        val e = engine(A, index = 0)
        e.removeAt(0)
        assertTrue(e.state.queue.isEmpty())
        assertEquals(-1, e.state.currentIndex)
    }

    // -- moves -------------------------------------------------------------------

    @Test
    fun draggingTheCurrentRowMovesThePlayPosition() {
        val e = engine(A, B, C, index = 1)
        e.move(1, 2)
        assertEquals(listOf(A, C, B), e.state.ids())
        assertEquals(2, e.state.currentIndex)
    }

    @Test
    fun moveUpcomingToFrontShiftsCurrentRight() {
        val e = engine(A, B, C, D, index = 1) // B current
        e.move(3, 0)
        assertEquals(listOf(D, A, B, C), e.state.ids())
        assertEquals(2, e.state.currentIndex)
    }

    @Test
    fun movePlayedToBackShiftsCurrentLeft() {
        val e = engine(A, B, C, D, index = 2) // C current
        e.move(0, 3)
        assertEquals(listOf(B, C, D, A), e.state.ids())
        assertEquals(1, e.state.currentIndex)
    }

    // -- clears ------------------------------------------------------------------

    @Test
    fun clearQueueKeepsOnlyTheCurrentRow() {
        val e = engine(A, B, C, index = 1)
        e.clearQueue()
        assertEquals(listOf(B), e.state.ids())
        assertEquals(0, e.state.currentIndex)
    }

    @Test
    fun clearUpcomingKeepsPlayedRowsAndCurrent() {
        val e = engine(A, B, C, D, index = 1)
        e.clearUpcoming()
        assertEquals(listOf(A, B), e.state.ids())
        assertEquals(1, e.state.currentIndex)
    }

    @Test
    fun clearQueueOnEmptyStateIsANoOp() {
        val e = QueueEngine()
        e.clearQueue()
        assertTrue(e.state.queue.isEmpty())
        assertEquals(-1, e.state.currentIndex)
    }

    // -- position + repeat --------------------------------------------------------

    @Test
    fun jumpClampsToTheQueueBounds() {
        val e = engine(A, B, C, index = 0)
        e.jumpTo(99)
        assertEquals(2, e.state.currentIndex)
        e.jumpTo(-5)
        assertEquals(0, e.state.currentIndex)
    }

    @Test
    fun moveToIndexOnEmptyQueueResetsToNone() {
        val e = QueueEngine()
        e.moveToIndex(3)
        assertEquals(-1, e.state.currentIndex)
    }

    @Test
    fun setRepeatUpdatesState() {
        val e = engine(A, index = 0)
        e.setRepeat(RepeatMode.ALL)
        assertEquals(RepeatMode.ALL, e.state.repeatMode)
    }

    @Test
    fun restoreWithoutPlayHistoryIsANoOp() {
        val e = engine(A, B, index = 0)
        e.restorePreviousQueue()
        assertEquals(listOf(A, B), e.state.ids())
    }

    private companion object {
        const val A = 1L
        const val B = 2L
        const val C = 3L
        const val D = 4L
        const val E = 5L
        const val X = 24L
        const val SEED = 42
    }
}
