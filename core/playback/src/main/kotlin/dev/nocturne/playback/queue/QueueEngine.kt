package dev.nocturne.playback.queue

import kotlin.random.Random

enum class RepeatMode { OFF, ONE, ALL }

data class QueueItem(val trackId: Long)

data class PlaybackState(
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = INDEX_NONE,
    val repeatMode: RepeatMode = RepeatMode.OFF,
) {
    val current: QueueItem? get() = queue.getOrNull(currentIndex)

    companion object {
        const val INDEX_NONE = -1
    }
}

/**
 * Pure queue engine with BlackPlayer-style single-list
 * behaviour. No Android types; the
 * coordinator binds it to the Media3 session (list ops -> setMediaItems,
 * player transitions -> [moveToIndex]).
 *
 * Model: one ordered queue + a current index (rows above = played, below =
 * upcoming); starting a new list replaces the queue and stashes the
 * previous state in a one-deep undo slot; [restorePreviousQueue] is an
 * involution.
 */
@Suppress("TooManyFunctions") // the function count IS the spec: every op in spec-queue §2's table
class QueueEngine(initialState: PlaybackState = PlaybackState()) {
    var state: PlaybackState = initialState
        private set

    private var undoSlot: PlaybackState? = null

    /** Replaces the queue with [trackIds], starting at [startIndex]; prior state -> undo slot. */
    fun play(
        trackIds: List<Long>,
        startIndex: Int = FIRST_INDEX,
    ): PlaybackState {
        if (trackIds.isEmpty()) return state
        stashUndo()
        state =
            state.copy(
                queue = trackIds.map(::QueueItem),
                currentIndex = startIndex.coerceIn(FIRST_INDEX, trackIds.lastIndex),
            )
        return state
    }

    /** Play Next: inserts immediately after the current row (selection order, FIFO). */
    fun playNext(trackIds: List<Long>): PlaybackState = insert(trackIds, state.currentIndex + 1)

    /** Add to Queue: appends at the queue's end (selection order, FIFO). */
    fun enqueue(trackIds: List<Long>): PlaybackState = insert(trackIds, state.queue.size)

    /** Removes the row at [index]; removing the current row lets the next row slide into place. */
    fun removeAt(index: Int): PlaybackState {
        if (index !in state.queue.indices) return state
        val queue = state.queue.toMutableList()
        queue.removeAt(index)
        val newIndex =
            when {
                index < state.currentIndex -> state.currentIndex - 1
                index == state.currentIndex ->
                    if (queue.isEmpty()) PlaybackState.INDEX_NONE else state.currentIndex.coerceAtMost(queue.lastIndex)
                else -> state.currentIndex
            }
        state = state.copy(queue = queue, currentIndex = newIndex)
        return state
    }

    /**
     * Drag reorder, current-tracking included: dragging the current row moves
     * the play position with it (as BlackPlayer does).
     */
    fun move(
        from: Int,
        to: Int,
    ): PlaybackState {
        if (from == to || from !in state.queue.indices || to !in state.queue.indices) return state
        val queue = state.queue.toMutableList()
        val item = queue.removeAt(from)
        queue.add(to, item)
        val current = state.currentIndex
        val newIndex =
            when {
                from == current -> to
                from < current && to <= current -> current // remove shifts left, insert shifts right: net zero
                from < current -> current - 1
                to <= current -> current + 1
                else -> current
            }
        state = state.copy(queue = queue, currentIndex = newIndex)
        return state
    }

    /** Clear queue: removes everything except the current row (spec-queue §2 default). */
    fun clearQueue(): PlaybackState {
        val current = state.current ?: return state.copy(queue = emptyList(), currentIndex = PlaybackState.INDEX_NONE)
        state = state.copy(queue = listOf(current), currentIndex = FIRST_INDEX)
        return state
    }

    /** Clear upcoming: removes the rows below the current row only. */
    fun clearUpcoming(): PlaybackState {
        if (state.currentIndex < 0) return state
        state = state.copy(queue = state.queue.subList(0, state.currentIndex + 1))
        return state
    }

    /** Queue-screen shuffle: reshuffles only the rows below the current row. */
    fun shuffleUpcoming(random: Random = Random.Default): PlaybackState {
        val firstUpcoming = state.currentIndex + 1
        if (firstUpcoming >= state.queue.size) return state
        val upcoming = state.queue.subList(firstUpcoming, state.queue.size).shuffled(random)
        state = state.copy(queue = state.queue.subList(0, firstUpcoming) + upcoming)
        return state
    }

    /** Now-Playing shuffle: reshuffles the whole queue; the current item keeps its position. */
    fun shuffleAll(random: Random = Random.Default): PlaybackState {
        val current = state.current ?: return shuffleUpcoming(random)
        val shuffled = state.queue.shuffled(random).toMutableList()
        val currentPosition = shuffled.indexOf(current)
        if (currentPosition != state.currentIndex) {
            val swap = shuffled[state.currentIndex]
            shuffled[state.currentIndex] = current
            shuffled[currentPosition] = swap
        }
        state = state.copy(queue = shuffled)
        return state
    }

    /** Restores the pre-[play] state; restoring again returns the newer state (involution). */
    fun restorePreviousQueue(): PlaybackState {
        val previous = undoSlot ?: return state
        undoSlot = state
        state = previous
        return state
    }

    /** Player-driven position sync (onMediaItemTransition). */
    fun moveToIndex(index: Int): PlaybackState {
        if (state.queue.isEmpty()) {
            state = state.copy(currentIndex = PlaybackState.INDEX_NONE)
        } else {
            state = state.copy(currentIndex = index.coerceIn(FIRST_INDEX, state.queue.lastIndex))
        }
        return state
    }

    /**
     * Replaces the whole state without touching the undo slot — used by the
     * launch restore path (disk -> engine), which is not a user "play" and
     * must not clobber the in-session restore-previous slot.
     */
    fun load(restored: PlaybackState): PlaybackState {
        state = restored
        return state
    }

    /** User jump within the queue (same state effect as [moveToIndex]). */
    fun jumpTo(index: Int): PlaybackState = moveToIndex(index)

    fun setRepeat(mode: RepeatMode): PlaybackState {
        state = state.copy(repeatMode = mode)
        return state
    }

    private fun insert(
        trackIds: List<Long>,
        position: Int,
    ): PlaybackState {
        if (trackIds.isEmpty()) return state
        val at = position.coerceIn(FIRST_INDEX, state.queue.size)
        val queue = state.queue.toMutableList()
        queue.addAll(at, trackIds.map(::QueueItem))
        val newIndex = if (at <= state.currentIndex) state.currentIndex + trackIds.size else state.currentIndex
        state = state.copy(queue = queue, currentIndex = newIndex)
        return state
    }

    private fun stashUndo() {
        undoSlot = state
    }

    private companion object {
        const val FIRST_INDEX = 0
    }
}
