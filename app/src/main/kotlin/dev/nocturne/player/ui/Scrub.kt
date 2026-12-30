package dev.nocturne.player.ui

/** What the grip says of a row, to so many letters; labels that aren't letters pay them no heed. */
typealias RowLabel = (row: Int, letters: Int) -> String?

/** The least share of the stretch a pair gets, against what it would have if all were alike. */
private const val LEAST_SHARE = 0.5f
private const val MIDDLE = 0.5f

/**
 * The rows under one first letter, from [first] on, with each one's first two
 * letters. Places along the run go from 0 to 1 by rows, except that a pair with
 * few of them is widened so that it can still be stopped on.
 */
class LetterRun(val first: Int, val pairs: List<String>) {
    private val starts = pairs.indices.filter { it == 0 || pairs[it] != pairs[it - 1] }
    private val sizes = starts.indices.map { (starts.getOrNull(it + 1) ?: pairs.size) - starts[it] }
    private val widths = sizes.map { maxOf(it.toFloat(), LEAST_SHARE * pairs.size / sizes.size) }
    private val width = widths.sum()

    /** How many different pairs there are. */
    val groups: Int get() = sizes.size

    fun pairOf(row: Int): String = pairs[(row - first).coerceIn(0, pairs.lastIndex)]

    fun placeOf(row: Int): Float {
        val at = (row - first).coerceIn(0, pairs.lastIndex)
        val group = starts.indexOfLast { it <= at }
        // The middle of the row's share, so that reading it back gives the same row.
        val into = (at - starts[group] + MIDDLE) / sizes[group]
        return (widths.take(group).sum() + widths[group] * into) / width
    }

    fun rowAt(place: Float): Int {
        var left = place.coerceIn(0f, 1f) * width
        var group = 0
        while (group < sizes.lastIndex && left >= widths[group]) left -= widths[group++]
        val into = (left / widths[group] * sizes[group]).toInt().coerceAtMost(sizes[group] - 1)
        return first + starts[group] + into
    }
}

/**
 * The run around [row] of rows with its first letter; null where rows have no
 * second letter to tell them apart by.
 */
fun letterRun(
    row: Int,
    total: Int,
    label: RowLabel,
): LetterRun? {
    val letter = label(row, 1)
    if (letter == null || label(row, 2) == letter) return null
    var first = row
    while (first > 0 && label(first - 1, 1) == letter) first--
    var last = row
    while (last < total - 1 && label(last + 1, 1) == letter) last++
    return LetterRun(first, (first..last).map { label(it, 2) ?: letter })
}

/**
 * A drag that carries on from where something already is: the finger at
 * [finger] stands for [value] (0 to 1), and the rest is shared out between there
 * and the two ends, so that nothing jumps and both ends can still be reached.
 */
data class Stretch(
    val top: Float,
    val finger: Float,
    val bottom: Float,
    val value: Float,
) {
    fun valueAt(y: Float): Float {
        val side = if (y < finger) finger - top else bottom - finger
        if (side <= 0f) return value
        val end = if (y < finger) 0f else 1f
        val gone = (kotlin.math.abs(y - finger) / side).coerceAtMost(1f)
        return value + (end - value) * gone
    }
}

/**
 * A stretch [length] long laid round the finger on a track [track] long. Where
 * the track runs out it is squeezed, but to no less than [room] a side.
 */
fun stretchAround(
    finger: Float,
    value: Float,
    length: Float,
    track: Float,
    room: Float,
): Stretch {
    fun side(
        wanted: Float,
        there: Float,
    ) = maxOf(minOf(wanted, there), minOf(wanted, room))

    val above = side(value * length, finger)
    val below = side((1f - value) * length, track - finger)
    return Stretch(finger - above, finger, finger + below, value)
}

/**
 * A letter the finger is leaning out to the left over. Its area of the track
 * grows with the lean, from what it has on the whole list ([natural]) to what
 * it has when pulled out ([full]), so that it gets harder to leave by accident.
 */
private class Lock(
    val run: LetterRun,
    private val natural: Stretch,
    private val full: Stretch,
) {
    /** [lean] is 0 to 1; [room] is the least slack each side of the finger when right out. */
    fun zone(
        lean: Float,
        room: Float,
    ): Stretch {
        val finger = natural.finger

        fun side(
            from: Float,
            to: Float,
        ) = maxOf(from + (to - from) * lean, from, room * lean)

        val above = side(finger - natural.top, finger - full.top)
        val below = side(natural.bottom - finger, full.bottom - finger)
        return Stretch(finger - above, finger, finger + below, full.value)
    }

    /** The first row of another letter that a finger at [y] has left [zone] for, if it has. */
    fun beyond(
        zone: Stretch,
        y: Float,
    ): Int? =
        when {
            y < zone.top -> run.first - 1
            y > zone.bottom -> run.first + run.pairs.size
            else -> null
        }
}

/** What a scrub needs of the list it moves. */
interface ScrubList {
    val total: Int
    val label: RowLabel

    /** How far down the list the view is, 0 to 1. */
    fun place(): Float

    /** The row across the middle of the view. */
    fun centreRow(): Int
}

/** Lengths, in pixels, that a scrub goes by. */
data class ScrubSizes(
    /** How far left of the grip's strip the finger must go to pull out, and come back to. */
    val pullOut: Float,
    val comeBack: Float,
    val perRow: Float,
    val perPair: Float,
    val shortest: Float,
    val room: Float,
)

/** Where a move of the finger puts the list: nowhere, a way down the whole of it, or on a row. */
sealed interface ScrubTo {
    data object Stay : ScrubTo

    data class Place(val at: Float) : ScrubTo

    data class Row(val index: Int) : ScrubTo
}

/**
 * How the grip then looks: [grip] is how far down its track (0 to 1), [label]
 * what the bubble says, [run] the ends of the letter's own stretch of the track
 * while it has one, and [pulled] whether it is out to the second letter.
 */
data class ScrubStep(
    val to: ScrubTo,
    val grip: Float,
    val label: String?,
    val run: ClosedFloatingPointRange<Float>? = null,
    val pulled: Boolean = false,
)

/**
 * Follows a finger dragging the grip. It runs the whole list; leaning left of
 * its strip holds it to the letter it is on, more firmly the further out; pulled
 * right out it runs only that letter's rows, and on moving back carries on
 * through the list from there.
 */
class Scrub(
    private val list: ScrubList,
    private val sizes: ScrubSizes,
    private val mayPull: Boolean,
) {
    private var run: LetterRun? = null
    private var lock: Lock? = null
    private var stretch: Stretch? = null
    private var row = 0
    private var at = 0f
    private var begun = false

    /** [x] is from the left of the grip's strip, [y] down the track, which is [track] long. */
    fun move(
        x: Float,
        y: Float,
        track: Float,
    ): ScrubStep {
        val held = run
        // Not on the first move: there is no place to hold to until one is taken.
        val lean = if (mayPull && begun) (-x / sizes.pullOut).coerceIn(0f, 1f) else 0f
        begun = true
        return when {
            held != null && x > -sizes.comeBack -> leave(y, track)
            held != null -> along(held, y, track)
            lean > 0f -> leaning(lean, y, track)
            else -> {
                if (lock != null) carryOn(at, y, track)
                whole(y, track)
            }
        }
    }

    private fun whole(
        y: Float,
        track: Float,
    ): ScrubStep {
        val grip = (y / track).coerceIn(0f, 1f)
        val next = stretch?.valueAt(y) ?: grip
        val to = if (stretch != null && next == at) ScrubTo.Stay else ScrubTo.Place(next)
        at = next
        return ScrubStep(to, grip, list.label(rowFor(at), 1))
    }

    private fun rowFor(place: Float): Int = (place * (list.total - 1)).toInt()

    /** Holds to the letter the list is at, or crosses to the next; where there is none to hold, runs on. */
    private fun leaning(
        lean: Float,
        y: Float,
        track: Float,
    ): ScrubStep {
        val held = lock ?: lockOn(named(), y, track) ?: return whole(y, track)
        val zone = held.zone(lean, sizes.room)
        // Right out is as far as it goes: it pulls the letter it has, wherever the finger is.
        val other = held.beyond(zone, y)?.takeIf { lean < 1f && it in 0 until list.total }
        val on = if (other == null) held else lockOn(other, y, track)
        return if (on == null) {
            carryOn(placeFor(row), y, track)
            ScrubStep(ScrubTo.Row(row), (y / track).coerceIn(0f, 1f), list.label(row, 1))
        } else {
            stretch = on.zone(lean, sizes.room)
            if (lean >= 1f) run = on.run
            val step = along(on.run, y, track)
            if (other == null) step else step.copy(to = ScrubTo.Row(row))
        }
    }

    /** The row whose letter the bubble is naming, or the middle of the view if that has the same. */
    private fun named(): Int {
        val named = rowFor(at)
        val centre = list.centreRow()
        return if (list.label(centre, 1) == list.label(named, 1)) centre else named
    }

    private fun lockOn(
        from: Int,
        y: Float,
        track: Float,
    ): Lock? {
        row = from
        lock =
            letterRun(from, list.total, list.label)?.let { found ->
                val value = found.placeOf(from)
                val perRow = track / (list.total - 1)
                val above = (from - found.first) * perRow
                val below = (found.first + found.pairs.size - from) * perRow
                val wanted = maxOf(found.pairs.size * sizes.perRow, found.groups * sizes.perPair, sizes.shortest)
                Lock(
                    found,
                    Stretch(y - above, y, y + below, value),
                    stretchAround(y, value, minOf(wanted, track), track, sizes.room),
                )
            }
        return lock
    }

    private fun along(
        held: LetterRun,
        y: Float,
        track: Float,
    ): ScrubStep {
        val ends = checkNotNull(stretch)
        val next = held.rowAt(ends.valueAt(y))
        // The first move off where it was pulled must not shift within the row already there.
        val to = if (next == row) ScrubTo.Stay else ScrubTo.Row(next)
        row = next
        at = placeFor(next)
        val pulled = run != null
        val shown = ends.top.coerceIn(0f, track)..ends.bottom.coerceIn(0f, track)
        val said = if (pulled) held.pairOf(row) else list.label(row, 1)
        return ScrubStep(to, (y / track).coerceIn(0f, 1f), said, shown, pulled)
    }

    /** Back in the middle of its share, so that [rowFor] gives the same row again. */
    private fun placeFor(row: Int): Float = ((row + MIDDLE) / (list.total - 1)).coerceAtMost(1f)

    /** Lets go of any letter and runs the whole list again from [place], without a jump. */
    private fun carryOn(
        place: Float,
        y: Float,
        track: Float,
    ) {
        run = null
        lock = null
        at = place
        stretch = stretchAround(y, place, track, track, sizes.room)
    }

    private fun leave(
        y: Float,
        track: Float,
    ): ScrubStep {
        carryOn(list.place(), y, track)
        return ScrubStep(ScrubTo.Stay, (y / track).coerceIn(0f, 1f), list.label(rowFor(at), 1))
    }
}
