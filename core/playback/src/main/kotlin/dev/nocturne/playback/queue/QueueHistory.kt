package dev.nocturne.playback.queue

import kotlin.math.abs

/** A queue as it was: what was in it and where playback had got to. */
data class QueueShot(
    val ids: List<Long>,
    val index: Int,
    val positionMs: Long,
    /** A new list took this one's place, so going back to it goes back to its song too. */
    val replaced: Boolean = false,
) {
    private val currentId: Long? get() = ids.getOrNull(index)

    /**
     * The row of [target] that the song playing now can carry on in, or null
     * when playback should go to where [target] was instead.
     */
    fun keptRow(target: QueueShot): Int? {
        if (target.replaced) return null
        return target.ids.indices.filter { target.ids[it] == currentId }.minByOrNull { abs(it - index) }
    }

    /** Without the songs that are [gone], still pointing at the same place. */
    fun without(gone: (Long) -> Boolean): QueueShot {
        val kept = ids.filterNot(gone)
        val before = ids.take(index).count { !gone(it) }
        return copy(ids = kept, index = before.coerceAtMost((kept.size - 1).coerceAtLeast(0)))
    }
}

/** Undo and redo over the queue. */
class QueueHistory(private val depth: Int = DEPTH) {
    private val back = ArrayDeque<QueueShot>()
    private val ahead = ArrayDeque<QueueShot>()
    val canUndo: Boolean get() = back.isNotEmpty()
    val canRedo: Boolean get() = ahead.isNotEmpty()

    /** [before] is about to be changed. */
    fun record(before: QueueShot) {
        back.addLast(before)
        if (back.size > depth) back.removeFirst()
        ahead.clear()
    }

    fun undo(now: QueueShot): QueueShot? = step(back, ahead, now)

    fun redo(now: QueueShot): QueueShot? = step(ahead, back, now)

    private fun step(
        from: ArrayDeque<QueueShot>,
        to: ArrayDeque<QueueShot>,
        now: QueueShot,
    ): QueueShot? {
        // A change that changed nothing isn't worth a press.
        while (from.lastOrNull()?.ids == now.ids) from.removeLast()
        val shot = from.removeLastOrNull()
        if (shot != null) to.addLast(now.copy(replaced = shot.replaced))
        return shot
    }

    private companion object {
        const val DEPTH = 20
    }
}
