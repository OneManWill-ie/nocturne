package dev.nocturne.library.scan

import dev.nocturne.library.db.TrackEntity

/** Persistence seam for the scanner — Room-backed in the app, fake in tests. */
interface TrackStore {
    suspend fun byPath(path: String): TrackEntity?

    suspend fun upsert(track: TrackEntity)

    suspend fun allPaths(): List<String>

    suspend fun deleteByPaths(paths: List<String>)

    suspend fun count(): Int
}
