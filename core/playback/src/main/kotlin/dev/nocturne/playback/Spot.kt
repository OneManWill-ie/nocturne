package dev.nocturne.playback

/** A place in the queue: which song, and how far into it. */
data class Spot(
    val index: Int,
    val positionMs: Long,
)

/**
 * Where winding by [deltaMs] from [here] lands. Past a song's end it carries on
 * into [next]; back past its start, into the end of [previous]. [lengthMs] is
 * zero or less for a length not known.
 */
fun wound(
    here: Spot,
    deltaMs: Long,
    next: Int?,
    previous: Int?,
    lengthMs: (Int) -> Long,
): Spot {
    val target = here.positionMs + deltaMs
    val length = lengthMs(here.index)
    return when {
        length > 0 && target >= length && next != null -> Spot(next, target - length)
        target < 0 && previous != null -> Spot(previous, (lengthMs(previous) + target).coerceAtLeast(0))
        length > 0 -> Spot(here.index, target.coerceIn(0, length))
        else -> Spot(here.index, target.coerceAtLeast(0))
    }
}
