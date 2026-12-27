package dev.nocturne.library.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * How often a file has been played, and when last (schema v3). Kept by path,
 * apart from the tracks, so that rescans never touch it.
 */
@Entity(tableName = "plays")
data class PlayEntity(
    @PrimaryKey val path: String,
    val count: Int,
    val lastPlayedMs: Long,
)

@Dao
interface PlayDao {
    @Query("SELECT * FROM plays")
    fun observeAll(): Flow<List<PlayEntity>>

    @Query("SELECT * FROM plays WHERE path = :path")
    suspend fun byPath(path: String): PlayEntity?

    @Upsert
    suspend fun put(play: PlayEntity)

    /** One more play of the file at [path], at [atMs]. */
    @Transaction
    suspend fun played(
        path: String,
        atMs: Long,
    ) = put(PlayEntity(path, (byPath(path)?.count ?: 0) + 1, atMs))

    @Query("DELETE FROM plays")
    suspend fun clear()

    /** Forgets one file's plays. */
    @Query("DELETE FROM plays WHERE path = :path")
    suspend fun forget(path: String)
}
