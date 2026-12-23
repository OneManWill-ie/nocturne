package dev.nocturne.playback.queue

/** What to hand the player after some saved tracks may have left the library. */
data class RestorePlan(
    val trackIds: List<Long>,
    val startIndex: Int,
    val positionMs: Long,
)

/**
 * Drops saved ids that are no longer [available], keeping the cursor on the
 * same track. If the current track itself is gone, the next survivor starts
 * from the top. Null when nothing survives.
 */
fun planRestore(
    saved: SavedQueue,
    available: Set<Long>,
): RestorePlan? {
    val survivors = saved.trackIds.filter { it in available }
    if (survivors.isEmpty()) return null
    val before = saved.trackIds.take(saved.currentIndex.coerceAtLeast(0)).count { it in available }
    val currentSurvived = saved.trackIds.getOrNull(saved.currentIndex) in available
    return RestorePlan(
        trackIds = survivors,
        startIndex = before.coerceAtMost(survivors.lastIndex),
        positionMs = if (currentSurvived) saved.positionMs else 0L,
    )
}
