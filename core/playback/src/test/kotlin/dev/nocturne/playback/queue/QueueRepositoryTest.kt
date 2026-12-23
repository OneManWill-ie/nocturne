package dev.nocturne.playback.queue

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueRepositoryTest {
    @Test
    fun saveAndRestoreRoundTrips() =
        runBlocking {
            val store = FakeQueueStore()
            val repo = QueueRepository(store)
            val engine = QueueEngine()
            engine.play(listOf(1L, 2L, 3L, 4L))
            engine.jumpTo(2)
            engine.setRepeat(RepeatMode.ALL)

            repo.save(engine.state, positionMs = 45_678L)

            val restored = repo.restore()!!
            assertEquals(listOf(1L, 2L, 3L, 4L), restored.trackIds)
            assertEquals(2, restored.currentIndex)
            assertEquals(RepeatMode.ALL, restored.repeatMode)
            assertEquals(45_678L, restored.positionMs)
        }

    @Test
    fun restoreIntoEngineRebuildsTheExactState() =
        runBlocking {
            val store = FakeQueueStore()
            val repo = QueueRepository(store)
            val source = QueueEngine()
            source.play(listOf(10L, 20L, 30L))
            source.jumpTo(1)
            repo.save(source.state, positionMs = 1_000L)

            val target = QueueEngine()
            val restored = repo.restore()!!
            target.load(
                PlaybackState(
                    queue = restored.trackIds.map(::QueueItem),
                    currentIndex = restored.currentIndex,
                    repeatMode = restored.repeatMode,
                ),
            )
            assertEquals(source.state.queue, target.state.queue)
            assertEquals(source.state.currentIndex, target.state.currentIndex)
            assertEquals(source.state.repeatMode, target.state.repeatMode)
        }

    @Test
    fun loadDoesNotTouchTheUndoSlot() =
        runBlocking {
            val store = FakeQueueStore()
            val repo = QueueRepository(store)
            val engine = QueueEngine()
            engine.play(listOf(10L, 20L))
            repo.save(engine.state, positionMs = 0L)

            // the engine already played something before the restore
            engine.play(listOf(99L))
            assertEquals(1, engine.state.queue.size)

            // restore from disk replaces state but does NOT stash the [99] state
            val restored = repo.restore()!!
            engine.load(
                PlaybackState(
                    queue = restored.trackIds.map(::QueueItem),
                    currentIndex = restored.currentIndex,
                    repeatMode = restored.repeatMode,
                ),
            )
            assertEquals(2, engine.state.queue.size)

            // the undo slot holds [10, 20] (stashed by play(99)), NOT the [99]
            // that load replaced — if load HAD stashed, restore would give [99] (size 1)
            engine.restorePreviousQueue()
            assertEquals(2, engine.state.queue.size) // still [10, 20] — the undo content
        }

    @Test
    fun cursorSaveKeepsTheTrackList() =
        runBlocking {
            val repo = QueueRepository(FakeQueueStore())
            val engine = QueueEngine()
            engine.play(listOf(1L, 2L, 3L))
            repo.save(engine.state, positionMs = 0L)

            repo.saveCursor(currentIndex = 2, repeatMode = RepeatMode.ONE, positionMs = 9_000L)

            val restored = repo.restore()!!
            assertEquals(listOf(1L, 2L, 3L), restored.trackIds)
            assertEquals(2, restored.currentIndex)
            assertEquals(RepeatMode.ONE, restored.repeatMode)
            assertEquals(9_000L, restored.positionMs)
        }

    @Test
    fun clearRemovesEverything() =
        runBlocking {
            val store = FakeQueueStore()
            val repo = QueueRepository(store)
            val engine = QueueEngine()
            engine.play(listOf(1L, 2L))
            repo.save(engine.state, positionMs = 0L)

            repo.clear()
            assertNull(repo.restore())
        }

    @Test
    fun restoreOnEmptyStoreIsNull() =
        runBlocking {
            val repo = QueueRepository(FakeQueueStore())
            assertNull(repo.restore())
        }

    @Test
    fun emptyQueueSaveRoundTrips() =
        runBlocking {
            val store = FakeQueueStore()
            val repo = QueueRepository(store)
            repo.save(PlaybackState(), positionMs = 0L)

            val restored = repo.restore()!!
            assertEquals(0, restored.trackIds.size)
            assertEquals(-1, restored.currentIndex)
        }

    private class FakeQueueStore : QueueStore {
        var saved: SavedQueue? = null

        override suspend fun save(queue: SavedQueue) {
            saved = queue
        }

        override suspend fun saveCursor(
            currentIndex: Int,
            repeatMode: RepeatMode,
            positionMs: Long,
        ) {
            saved = saved?.copy(currentIndex = currentIndex, repeatMode = repeatMode, positionMs = positionMs)
        }

        override suspend fun restore(): SavedQueue? = saved

        override suspend fun clear() {
            saved = null
        }
    }
}
