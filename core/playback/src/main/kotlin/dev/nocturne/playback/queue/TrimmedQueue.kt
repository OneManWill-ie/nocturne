package dev.nocturne.playback.queue

/** A queue with some songs gone: what is left and where to carry on in it. */
data class TrimmedQueue(val ids: List<Long>, val index: Int, val currentStays: Boolean)

/** If the song at [current] goes too, the queue starts again from the top. */
fun trimmedQueue(
    ids: List<Long>,
    current: Int,
    stays: (Long) -> Boolean,
): TrimmedQueue {
    val currentStays = ids.getOrNull(current)?.let(stays) == true
    val index = if (currentStays) ids.take(current).count(stays) else 0
    return TrimmedQueue(ids.filter(stays), index, currentStays)
}
