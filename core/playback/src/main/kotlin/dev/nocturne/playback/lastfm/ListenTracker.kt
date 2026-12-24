package dev.nocturne.playback.lastfm

/**
 * Follows the song that is on, counting only the time it was really playing,
 * and hands each one that counts to [onListen], once.
 */
class ListenTracker(
    /** Milliseconds that only ever go forward. */
    private val elapsed: () -> Long,
    /** Seconds since 1970. */
    private val now: () -> Long,
    /** Whether so much of a song of that length is enough. */
    private val counts: (durationMs: Long, playedMs: Long) -> Boolean = ::countsAsListen,
    private val onListen: (Listen) -> Unit,
) {
    private var song: Listen? = null
    private var playedMs = 0L
    private var since: Long? = null
    private var sent = false

    /** The song that is on, with what is known of it so far. */
    val current: Listen? get() = song

    /** A new song is on, or none. The one before is settled first. */
    fun start(next: Listen?) {
        pause()
        song = next
        playedMs = 0
        sent = false
    }

    fun play() {
        val playing = song ?: return
        if (since != null) return
        since = elapsed()
        if (playing.startedAt == 0L) song = playing.copy(startedAt = now())
    }

    /** Also the moment to send a song that has been heard enough. */
    fun pause() {
        since?.let { playedMs += elapsed() - it }
        since = null
        val heard = song ?: return
        if (!sent && counts(heard.durationMs, playedMs)) {
            sent = true
            onListen(heard)
        }
    }

    /** The length is often only known once the file has been opened. */
    fun duration(ms: Long) {
        if (ms > 0) song = song?.copy(durationMs = ms)
    }
}
