package dev.nocturne.library.db

import dev.nocturne.library.scan.TrackStore

/** Room-backed [TrackStore]; upserts are path-keyed (single scanner writer). */
class RoomTrackStore private constructor(private val dao: LibraryDao) : TrackStore {
    override suspend fun byPath(path: String): TrackEntity? = dao.byPath(path)

    override suspend fun upsert(track: TrackEntity) {
        val existing = dao.byPath(track.path)
        if (existing != null) {
            dao.update(track.copy(id = existing.id))
        } else {
            dao.insert(track)
        }
    }

    override suspend fun allPaths(): List<String> = dao.allPaths()

    override suspend fun deleteByPaths(paths: List<String>) {
        paths.chunked(SQL_CHUNK).forEach { dao.deleteByPaths(it) }
    }

    override suspend fun count(): Int = dao.count()

    override suspend fun byPaths(paths: List<String>): List<TrackEntity> {
        return paths.chunked(SQL_CHUNK).flatMap { chunk -> dao.byPaths(chunk) }
    }

    override suspend fun upsertAll(tracks: List<TrackEntity>) {
        val existing = byPaths(tracks.map(TrackEntity::path)).associateBy(TrackEntity::path)
        dao.upsertAllTracks(
            tracks.map { track ->
                existing[track.path]?.let { track.copy(id = it.id) } ?: track
            },
        )
    }

    companion object {
        fun from(database: LibraryDatabase): RoomTrackStore = RoomTrackStore(database.dao())

        // SQLite host-parameter limit is 999; stay well under it
        private const val SQL_CHUNK = 500
    }
}
