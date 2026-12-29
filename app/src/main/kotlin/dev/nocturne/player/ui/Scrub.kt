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
 * what the bubble says, and [run] the ends of the stretched letter while pulled
 * out.
 */
data class ScrubStep(
    val to: ScrubTo,
    val grip: Float,
    val label: String?,
    val run: ClosedFloatingPointRange<Float>? = null,
)

/**
 * Follows a finger dragging the grip. It runs the whole list until pulled out to
 * the left, then only the rows under one first letter, and on moving back
 * carries on through the list from there.
 */
class Scrub(
    private val list: ScrubList,
    private val sizes: ScrubSizes,
    private val mayPull: Boolean,
) {
    private var run: LetterRun? = null
    private var stretch: Stretch? = null
    private var row = 0
    private var at = 0f

    /** [x] is from the left of the grip's strip, [y] down the track, which is [track] long. */
    fun move(
        x: Float,
        y: Float,
        track: Float,
    ): ScrubStep {
        val held = run
        return when {
            held != null && x > -sizes.comeBack -> leave(y, track)
            held != null -> along(held, y, track)
            mayPull && x < -sizes.pullOut -> pull(y, track) ?: whole(y, track)
            else -> whole(y, track)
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

    /** Locks onto a letter where the list is now; null where there is none to lock onto. */
    private fun pull(
        y: Float,
        track: Float,
    ): ScrubStep? {
        // The middle of the view, unless the bubble was naming another letter than is there.
        val named = rowFor(at)
        val centre = list.centreRow()
        val from = if (list.label(centre, 1) == list.label(named, 1)) centre else named
        val found = letterRun(from, list.total, list.label) ?: return null
        val wanted = maxOf(found.pairs.size * sizes.perRow, found.groups * sizes.perPair, sizes.shortest)
        run = found
        row = from
        stretch = stretchAround(y, found.placeOf(from), minOf(wanted, track), track, sizes.room)
        return step(found, ScrubTo.Stay, y, track)
    }

    private fun along(
        held: LetterRun,
        y: Float,
        track: Float,
    ): ScrubStep {
        val next = held.rowAt(checkNotNull(stretch).valueAt(y))
        // The first move off where it was pulled must not shift within the row already there.
        val to = if (next == row) ScrubTo.Stay else ScrubTo.Row(next)
        row = next
        return step(held, to, y, track)
    }

    private fun step(
        held: LetterRun,
        to: ScrubTo,
        y: Float,
        track: Float,
    ): ScrubStep {
        val ends = checkNotNull(stretch)
        val shown = ends.top.coerceIn(0f, track)..ends.bottom.coerceIn(0f, track)
        return ScrubStep(to, (y / track).coerceIn(0f, 1f), held.pairOf(row), shown)
    }

    private fun leave(
        y: Float,
        track: Float,
    ): ScrubStep {
        run = null
        at = list.place()
        stretch = stretchAround(y, at, track, track, sizes.room)
        return ScrubStep(ScrubTo.Stay, (y / track).coerceIn(0f, 1f), list.label(rowFor(at), 1))
    }
}
