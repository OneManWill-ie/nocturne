package dev.nocturne.library.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Queue persistence (spec-queue §3): the queue as an ordered track-id list.
 * Rows are replaced wholesale on save — the queue is a snapshot, not a log.
 */
@Entity(tableName = "queue_items", indices = [Index("trackId")])
data class QueueItemEntity(
    @PrimaryKey val position: Int,
    val trackId: Long,
)

/**
 * Playback state singleton (row [RoomQueueStore.STATE_ROW]): current index,
 * repeat mode, and the position within the current track at save time.
 */
@Entity(tableName = "playback_state")
data class PlaybackStateEntity(
    @PrimaryKey val id: Int,
    val currentIndex: Int,
    val repeatMode: String,
    val positionMs: Long,
)
