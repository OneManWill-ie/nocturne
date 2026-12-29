package dev.nocturne.playback

import android.content.Context
import android.widget.Toast
import androidx.media3.common.Player
import dev.nocturne.playback.log.EventLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A file on the phone opens in a blink: loading for this long, it never will. */
internal const val STALLED_AFTER_MS = 8_000L

/** How often one song is started again before it is left alone. */
internal const val STALL_RETRIES = 2

/** Whether the player is loading when it should be heard. */
internal fun waitsToPlay(
    playWhenReady: Boolean,
    state: Int,
    suppression: Int,
): Boolean =
    playWhenReady &&
        state == Player.STATE_BUFFERING &&
        suppression == Player.PLAYBACK_SUPPRESSION_REASON_NONE

/**
 * Times how long a song has been waiting to play, and calls [restart] when that
 * is too long: [STALL_RETRIES] times for one song at most.
 */
internal class StallWatch(
    private val scope: CoroutineScope,
    private val restart: () -> Unit,
) {
    private var timing: Job? = null
    private var song: String? = null
    private var tries = 0

    /** The state of things: the song at the head of the player, and whether it [waits] or plays. */
    fun see(
        current: String?,
        waits: Boolean,
        playing: Boolean,
    ) {
        if (current != song) {
            song = current
            tries = 0
            stop()
        }
        if (playing) tries = 0
        if (!waits) {
            stop()
        } else if (timing?.isActive != true && tries < STALL_RETRIES) {
            timing =
                scope.launch {
                    delay(STALLED_AFTER_MS)
                    tries++
                    timing = null
                    restart()
                }
        }
    }

    fun stop() {
        timing?.cancel()
        timing = null
    }
}

/**
 * Starts a song again that is stuck loading, so that the music doesn't just
 * stop between one song and the next. The queue and the place in it are kept.
 */
internal class StallGuard(
    private val context: Context,
    private val player: Player,
    scope: CoroutineScope,
) : Player.Listener {
    private val watch = StallWatch(scope, ::restart)

    override fun onEvents(
        player: Player,
        events: Player.Events,
    ) {
        val waits = waitsToPlay(player.playWhenReady, player.playbackState, player.playbackSuppressionReason)
        watch.see(player.currentMediaItem?.mediaId, waits, player.isPlaying)
    }

    fun stop() {
        player.removeListener(this)
        watch.stop()
    }

    private fun restart() {
        val path = player.currentMediaItem?.localConfiguration?.uri?.lastPathSegment
        // What the player had when it stuck, to tell one cause from another.
        val had = "${player.totalBufferedDuration} ms buffered, " + if (player.isLoading) "loading" else "not loading"
        EventLog.warn("Stuck loading $path at ${player.currentPosition} ms ($had); starting it again")
        // Said aloud, so that whoever it happens to can tell us it did.
        Toast.makeText(context, "Restarted a song that was stuck loading", Toast.LENGTH_SHORT).show()
        // Stopping lets go of everything half-loaded; preparing reads it afresh from the same place.
        player.stop()
        player.prepare()
    }
}
