package dev.nocturne.library.scan

/**
 * When to look at the files again after hearing that something changed: once
 * it has gone quiet, so that a sync bringing many files is read once, but not
 * put off for ever by one that goes on, nor run straight after another look.
 */
class LookPacing(
    private val quietMs: Long = QUIET_MS,
    private val longestMs: Long = LONGEST_MS,
    private val gapMs: Long = GAP_MS,
) {
    private var firstHeard: Long? = null

    /** Told of a change at [nowMs]: how long to wait from now before looking. */
    fun heard(
        nowMs: Long,
        lastLookMs: Long?,
    ): Long {
        val first = firstHeard ?: nowMs.also { firstHeard = it }
        val settled = minOf(quietMs, first + longestMs - nowMs)
        val spaced = lastLookMs?.let { it + gapMs - nowMs } ?: 0L
        return maxOf(settled, spaced, 0L)
    }

    /** The look is under way: the next change starts afresh. */
    fun looking() {
        firstHeard = null
    }

    private companion object {
        const val QUIET_MS = 3_000L
        const val LONGEST_MS = 20_000L
        const val GAP_MS = 15_000L
    }
}
