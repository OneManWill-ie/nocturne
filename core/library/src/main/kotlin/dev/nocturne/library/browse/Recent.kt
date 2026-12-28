package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.db.arrivedMs

/**
 * Songs newest first by the day they arrived, with the songs an album got on one
 * day kept together in their order.
 */
fun newestFirst(tracks: List<TrackEntity>): List<TrackEntity> =
    tracks
        .groupBy { (albumKey(it) ?: it.path) to it.arrivedMs / MS_PER_DAY }
        .values
        .sortedByDescending { arrived -> arrived.maxOf { it.arrivedMs } }
        .flatMap { it.sortedWith(albumOrder) }

private const val MS_PER_DAY = 86_400_000L
