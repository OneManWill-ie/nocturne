package dev.nocturne.library.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert

@Dao
@Suppress("TooManyFunctions") // a DAO's function count IS the data surface
interface LibraryDao {
    @Query("SELECT * FROM tracks WHERE path = :path LIMIT 1")
    suspend fun byPath(path: String): TrackEntity?

    @Insert
    suspend fun insert(track: TrackEntity): Long

    @Update
    suspend fun update(track: TrackEntity)

    @Query("SELECT path FROM tracks")
    suspend fun allPaths(): List<String>

    @Query("DELETE FROM tracks WHERE path IN (:paths)")
    suspend fun deleteByPaths(paths: List<String>)

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun count(): Int

    @Query("SELECT * FROM tracks ORDER BY path")
    suspend fun all(): List<TrackEntity>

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

    @Upsert
    suspend fun upsertPlaybackState(state: PlaybackStateEntity)

    @Query("SELECT * FROM playback_state WHERE id = :id")
    suspend fun playbackState(id: Int): PlaybackStateEntity?

    @Query("DELETE FROM playback_state")
    suspend fun clearPlaybackState()
}
