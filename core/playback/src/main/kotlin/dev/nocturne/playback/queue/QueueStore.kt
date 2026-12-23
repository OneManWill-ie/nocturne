package dev.nocturne.playback.queue

import dev.nocturne.library.db.LibraryDao
import dev.nocturne.library.db.PlaybackStateEntity
import dev.nocturne.library.db.QueueItemEntity

/** What gets persisted: the queue (ordered track ids), position, and repeat. */
data class SavedQueue(
    val trackIds: List<Long>,
    val currentIndex: Int,
    val repeatMode: RepeatMode,
    val positionMs: Long,
)

/** Persistence seam for the queue — Room-backed in the app, fake in tests. */
interface QueueStore {
    suspend fun save(queue: SavedQueue)

    suspend fun restore(): SavedQueue?

    suspend fun clear()
}

/**
 * Room-backed [QueueStore]: queue rows are replaced wholesale and the state
 * row is a singleton; save/restore round-trips the engine's whole state.
 * Single-scanner/single-writer rules apply (save rides one writer).
 */
class RoomQueueStore(private val dao: LibraryDao) : QueueStore {
    override suspend fun save(queue: SavedQueue) {
        dao.clearQueueItems()
        dao.upsertQueueItems(
            queue.trackIds.mapIndexed { position, trackId -> QueueItemEntity(position, trackId) },
        )
        dao.upsertPlaybackState(
            PlaybackStateEntity(
                id = STATE_ROW,
                currentIndex = queue.currentIndex,
                repeatMode = queue.repeatMode.name,
                positionMs = queue.positionMs,
            ),
        )
    }

    override suspend fun restore(): SavedQueue? {
        val state = dao.playbackState(STATE_ROW) ?: return null
        val trackIds =
            dao.queueItems()
                .sortedBy(QueueItemEntity::position)
                .map(QueueItemEntity::trackId)
        return SavedQueue(
            trackIds = trackIds,
            currentIndex = state.currentIndex,
            repeatMode = RepeatMode.valueOf(state.repeatMode),
            positionMs = state.positionMs,
        )
    }

    override suspend fun clear() {
        dao.clearQueueItems()
        dao.clearPlaybackState()
    }

    companion object {
        const val STATE_ROW = 1
    }
}
