package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/** The lengths [known] (path to milliseconds) can fill in, by track id. */
fun durationsToFill(
    tracks: List<TrackEntity>,
    known: Map<String, Long>,
): Map<Long, Long> =
    tracks
        .filter { it.durationMs == null }
        .mapNotNull { track -> known[track.path]?.takeIf { it > 0L }?.let { track.id to it } }
        .toMap()
