package dev.nocturne.playback

/**
 * Where jumping an album lands, given the album of every song in the queue in
 * playing order. Forward is the next run of another album. Back is the start of
 * this run, or from there the start of the run before. Null when there is no
 * such place in the queue.
 */
fun albumStep(
    albums: List<String>,
    current: Int,
    forward: Boolean,
): Int? =
    when {
        current !in albums.indices -> null
        forward -> (current + 1..albums.lastIndex).firstOrNull { albums[it] != albums[current] }
        else -> backFrom(albums, current)
    }

private fun backFrom(
    albums: List<String>,
    current: Int,
): Int? {
    fun runStart(at: Int): Int {
        var start = at
        while (start > 0 && albums[start - 1] == albums[at]) start--
        return start
    }
    val start = runStart(current)
    return when {
        start < current -> start
        start > 0 -> runStart(start - 1)
        else -> null
    }
}
