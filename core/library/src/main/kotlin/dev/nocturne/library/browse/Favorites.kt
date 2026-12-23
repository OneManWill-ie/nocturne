package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/** [tracks] with the hearts that being in [listed] gives them, in place of the stored ones. */
fun markFavorites(
    tracks: List<TrackEntity>,
    listed: List<TrackEntity>,
): List<TrackEntity> {
    val ids = listed.map { it.id }.toHashSet()
    return tracks.map { if (it.favorite == (it.id in ids)) it else it.copy(favorite = it.id in ids) }
}

internal fun favorites(
    tracks: List<TrackEntity>,
    order: List<TrackEntity>?,
): List<TrackEntity> {
    if (order == null) return tracks.filter { it.favorite }
    val byId = tracks.associateBy { it.id }
    return order.mapNotNull { byId[it.id] }.distinctBy { it.id }
}
