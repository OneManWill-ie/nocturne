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

    override suspend fun deleteByPaths(paths: List<String>) = dao.deleteByPaths(paths)

    override suspend fun count(): Int = dao.count()

    companion object {
        fun from(database: LibraryDatabase): RoomTrackStore = RoomTrackStore(database.dao())
    }
}
