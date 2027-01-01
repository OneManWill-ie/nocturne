package dev.nocturne.library.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
@Suppress("TooManyFunctions") // a DAO's function count IS the data surface
interface LibraryDao {
    @Query("SELECT * FROM tracks WHERE path = :path LIMIT 1")
    suspend fun byPath(path: String): TrackEntity?

    @Insert
    suspend fun insert(track: TrackEntity): Long

    @Update
    suspend fun update(track: TrackEntity)

    // The reads of the whole table are transactions: a long result is fetched a window
    // at a time, and rows removed in between (as a scan does) would crash the read.

    @Transaction
    @Query("SELECT path FROM tracks")
    suspend fun allPaths(): List<String>

    @Query("DELETE FROM tracks WHERE path IN (:paths)")
    suspend fun deleteByPaths(paths: List<String>)

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun count(): Int

    @Transaction
    @Query("SELECT * FROM tracks ORDER BY path")
    suspend fun all(): List<TrackEntity>

    /** Callers chunk [ids] under SQLite's 999-variable limit. */
    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<TrackEntity>

    @Transaction
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE, artist COLLATE NOCASE")
    suspend fun allByTitle(): List<TrackEntity>

    /** Re-emits whenever the table changes. */
    @Transaction
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE, artist COLLATE NOCASE")
    fun observeAllByTitle(): Flow<List<TrackEntity>>

    /** Songs saved over since [since] go by the date on their file again. */
    @Query(
        "UPDATE tracks SET addedMs = NULL " +
            "WHERE addedMs IS NOT NULL AND lastModifiedMs > addedMs AND lastModifiedMs >= :since",
    )
    suspend fun arriveAgain(since: Long)

    @Query("UPDATE tracks SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(
        id: Long,
        favorite: Boolean,
    )

    @Query("UPDATE tracks SET rating = :rating WHERE id = :id")
    suspend fun setRating(
        id: Long,
        rating: Int,
    )

    /** After the app itself rewrites a file, so the next scan doesn't think it changed elsewhere. */
    @Query("UPDATE tracks SET sizeBytes = :sizeBytes WHERE id = :id")
    suspend fun setSize(
        id: Long,
        sizeBytes: Long,
    )

    @Query("UPDATE tracks SET durationMs = :durationMs WHERE id = :id")
    suspend fun setDuration(
        id: Long,
        durationMs: Long,
    )

    /** In one go, so the library is redrawn once. */
    @Transaction
    suspend fun setDurations(durations: Map<Long, Long>) {
        for ((id, durationMs) in durations) setDuration(id, durationMs)
    }

    // -- batch scan support ------------------------------------------------------

    @Query("SELECT * FROM tracks WHERE path IN (:paths)")
    suspend fun byPaths(paths: List<String>): List<TrackEntity>

    @Upsert
    suspend fun upsertAllTracks(tracks: List<TrackEntity>)

    // -- queue persistence (schema v2, spec-queue §3) ------------------------------

    @Query("SELECT * FROM queue_items ORDER BY position")
    suspend fun queueItems(): List<QueueItemEntity>

    @Upsert
    suspend fun upsertQueueItems(items: List<QueueItemEntity>)

    @Query("DELETE FROM queue_items")
    suspend fun clearQueueItems()

    /** Atomic swap: a process death mid-save must not leave a half-written queue. */
    @Transaction
    suspend fun replaceQueue(
        items: List<QueueItemEntity>,
        state: PlaybackStateEntity,
    ) {
        clearQueueItems()
        upsertQueueItems(items)
        upsertPlaybackState(state)
    }

    @Upsert
    suspend fun upsertPlaybackState(state: PlaybackStateEntity)

    @Query("SELECT * FROM playback_state WHERE id = :id")
    suspend fun playbackState(id: Int): PlaybackStateEntity?

    @Query("DELETE FROM playback_state")
    suspend fun clearPlaybackState()
}
