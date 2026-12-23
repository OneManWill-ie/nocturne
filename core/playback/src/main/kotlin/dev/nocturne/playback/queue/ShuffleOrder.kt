package dev.nocturne.playback.queue

import kotlin.random.Random

/**
 * The queue after one of the two shuffles (spec-queue §2), as track ids. The
 * current row keeps its index; [wholeQueue] false leaves played rows alone.
 */
fun shuffledOrder(
    trackIds: List<Long>,
    currentIndex: Int,
    wholeQueue: Boolean,
    random: Random = Random.Default,
): List<Long> {
    val engine = QueueEngine(PlaybackState(trackIds.map(::QueueItem), currentIndex))
    val state = if (wholeQueue) engine.shuffleAll(random) else engine.shuffleUpcoming(random)
    return state.queue.map(QueueItem::trackId)
}
