@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.queue.shuffledOrder
import dev.nocturne.playback.queue.trimmedQueue
import kotlin.random.Random

/*
 * spec-queue §2 operations on the player's own list (the player IS the queue).
 * Items are always rebuilt from the library: a controller's copies of queued
 * items have no URI, so handing them back would leave them unplayable.
 */

fun Player.queueIds(): List<Long> = (0 until mediaItemCount).mapNotNull { getMediaItemAt(it).mediaId.toLongOrNull() }

fun Player.playNext(tracks: List<TrackEntity>) = insert(tracks, currentMediaItemIndex + 1)

fun Player.addToQueue(tracks: List<TrackEntity>) = insert(tracks, mediaItemCount)

private fun Player.insert(
    tracks: List<TrackEntity>,
    at: Int,
) {
    val wasEmpty = mediaItemCount == 0
    addMediaItems(at.coerceIn(0, mediaItemCount), tracks.map(::trackToMediaItem))
    if (wasEmpty) {
        prepare()
        play()
    }
}

/**
 * Drops queued songs that aren't in [tracks], by id. The list is replaced in one
 * go: taking thousands of rows out one at a time runs the player out of memory.
 */
fun Player.keepInQueue(tracks: Map<Long, TrackEntity>) {
    val ids = queueIds()
    if (ids.size != mediaItemCount || ids.all { it in tracks }) return
    val kept = trimmedQueue(ids, currentMediaItemIndex) { it in tracks }
    if (!kept.currentStays) pause()
    val position = if (kept.currentStays) currentPosition else 0L
    setMediaItems(kept.ids.mapNotNull(tracks::get).map(::trackToMediaItem), kept.index, position)
}

/**
 * Which rows to move, and where the first of them goes, to take the row at
 * [from] to [to]. A controller handed a row from above that lands on the
 * [current] one keeps its old index, and calls the moved song the playing one
 * until the session puts it right. Moving the rows in between up a place, the
 * current one among them, leaves the same order without that.
 */
internal fun queueMove(
    from: Int,
    to: Int,
    current: Int,
): Pair<IntRange, Int> = if (from < to && to == current) from + 1..to to from else from..from to to

/** Moves one row of the queue. */
fun Player.moveInQueue(
    from: Int,
    to: Int,
) {
    val (rows, newIndex) = queueMove(from, to, currentMediaItemIndex)
    moveMediaItems(rows.first, rows.last + 1, newIndex)
}

/** Removes every row after the current one. */
fun Player.clearUpcoming() {
    val from = currentMediaItemIndex + 1
    if (from < mediaItemCount) removeMediaItems(from, mediaItemCount)
}

/** Removes everything but the current row, which keeps playing. */
fun Player.clearQueue() {
    clearUpcoming()
    if (currentMediaItemIndex > 0) removeMediaItems(0, currentMediaItemIndex)
}

/** Shuffles around the current item without interrupting it. */
fun Player.shuffleQueue(
    wholeQueue: Boolean,
    random: Random = Random.Default,
    track: (Long) -> TrackEntity?,
) {
    val ids = queueIds()
    val current = currentMediaItemIndex
    if (ids.size != mediaItemCount || current !in ids.indices) return
    val items = shuffledOrder(ids, current, wholeQueue, random).map { id -> track(id)?.let(::trackToMediaItem) }
    // Never drop rows silently: leave the queue alone if a track has gone.
    if (items.any { it == null }) return
    val rows = items.filterNotNull()
    if (current + 1 < rows.size) replaceMediaItems(current + 1, rows.size, rows.subList(current + 1, rows.size))
    if (wholeQueue && current > 0) replaceMediaItems(0, current, rows.subList(0, current))
}
