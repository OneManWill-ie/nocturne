package dev.nocturne.playback.queue

/**
 * Binds the engine to a [QueueStore]: snapshot on save, rebuild on restore.
 * The service (M3 wiring) calls save on every queue change plus periodic
 * position snapshots, and restore on launch — playback itself stays paused
 * until the user presses play (spec-queue §3).
 */
class QueueRepository(private val store: QueueStore) {
    suspend fun save(
        state: PlaybackState,
        positionMs: Long,
    ) {
        store.save(
            SavedQueue(
                trackIds = state.queue.map(QueueItem::trackId),
                currentIndex = state.currentIndex,
                repeatMode = state.repeatMode,
                positionMs = positionMs,
            ),
        )
    }

    suspend fun saveCursor(
        currentIndex: Int,
        repeatMode: RepeatMode,
        positionMs: Long,
    ) = store.saveCursor(currentIndex, repeatMode, positionMs)

    suspend fun restore(): SavedQueue? = store.restore()

    suspend fun clear() = store.clear()
}
