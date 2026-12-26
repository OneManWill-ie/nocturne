@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import androidx.media3.common.C
import androidx.media3.common.FlagSet
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How far into a song Previous starts it again, when that is switched on. */
internal const val RESTART_AFTER_MS = 5_000L

private const val SOFT_SEEK_MS = 100L
private const val STEP_MS = 16L
private const val SEEK_WAIT_MS = 2_000L

/**
 * The state the outside world is told. A file on the phone loads in a blink, so
 * saying "loading" only flashes a spinner where the pause button was.
 */
internal fun shownState(
    state: Int,
    meantToPlay: Boolean,
): Int = if (state == Player.STATE_BUFFERING && meantToPlay) Player.STATE_READY else state

/** Whether Previous goes to the start of this song rather than the one before. */
internal fun restartsSong(
    positionMs: Long,
    restarts: Boolean,
    hasPrevious: Boolean,
): Boolean = !hasPrevious || restarts && positionMs > RESTART_AFTER_MS

/** The volume [elapsedMs] into a fade of [lengthMs] from [from] to [to]. */
internal fun fadeLevel(
    from: Float,
    to: Float,
    elapsedMs: Long,
    lengthMs: Long,
): Float = if (elapsedMs >= lengthMs) to else from + (to - from) * (elapsedMs.coerceAtLeast(0).toFloat() / lengthMs)

/**
 * The player as the session, the widgets and every controller see it: play and
 * pause fade, seeks start softly, Previous follows the setting, and loading
 * between songs is not announced. The player inside stays the queue.
 */
@Suppress("TooManyFunctions") // one override for each way of asking the player
internal class SessionPlayer(
    private val player: Player,
    private val scope: CoroutineScope,
    private val choices: () -> PlaybackChoices,
) : ForwardingPlayer(player) {
    private val listeners = LinkedHashSet<Player.Listener>()

    /** A pause on its way: already announced, not yet carried out. */
    private var pausing: Job? = null
    private var rising: Job? = null

    /** The volume to come back to; the sleep timer may have it below full. */
    private var level = 1f

    init {
        // Anything else that pauses or plays the player (a call, the sleep timer) wins.
        player.addListener(
            object : Player.Listener {
                override fun onPlayWhenReadyChanged(
                    playWhenReady: Boolean,
                    reason: Int,
                ) {
                    if (pausing != null) stopFading()
                }
            },
        )
    }

    override fun addListener(listener: Player.Listener) {
        listeners.add(listener)
        super.addListener(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners.remove(listener)
        super.removeListener(listener)
    }

    override fun getPlaybackState(): Int = shownState(super.getPlaybackState(), super.getPlayWhenReady())

    override fun getMediaMetadata(): MediaMetadata {
        return placedInQueue(super.getMediaMetadata(), currentMediaItemIndex, mediaItemCount)
    }

    override fun getPlayWhenReady(): Boolean = pausing == null && super.getPlayWhenReady()

    override fun isPlaying(): Boolean = pausing == null && super.isPlaying()

    override fun play() = resume()

    override fun pause() = fadeOut()

    override fun setPlayWhenReady(playWhenReady: Boolean) = if (playWhenReady) resume() else fadeOut()

    override fun getMaxSeekToPreviousPosition(): Long {
        return if (choices().previousRestarts) RESTART_AFTER_MS else Long.MAX_VALUE
    }

    override fun seekToPrevious() {
        if (restartsSong(currentPosition, choices().previousRestarts, hasPreviousMediaItem())) {
            seekTo(0)
        } else {
            finishPause()
            player.seekToPreviousMediaItem()
        }
    }

    override fun seekTo(positionMs: Long) = softly { player.seekTo(positionMs) }

    override fun seekTo(
        mediaItemIndex: Int,
        positionMs: Long,
    ) {
        if (mediaItemIndex == currentMediaItemIndex && positionMs != C.TIME_UNSET) {
            softly { player.seekTo(mediaItemIndex, positionMs) }
        } else {
            finishPause()
            player.seekTo(mediaItemIndex, positionMs)
        }
    }

    override fun seekBack() = softly { player.seekBack() }

    override fun seekForward() = softly { player.seekForward() }

    private fun resume() {
        val length = choices().fade.ms
        val interrupted = pausing != null
        if (super.getPlayWhenReady() && !interrupted) return
        if (!interrupted && rising == null) level = player.volume
        val from = if (interrupted) player.volume else 0f
        stopFading()
        if (length > 0) player.volume = from
        player.play()
        if (interrupted) announce(playing = true)
        if (length > 0) rising = scope.launch { ramp(from, level, length) }
    }

    private fun fadeOut() {
        if (pausing != null) return
        val length = choices().fade.ms
        if (length == 0L || !super.isPlaying()) {
            stopFading()
            player.pause()
            return
        }
        if (rising == null) level = player.volume
        rising?.cancel()
        rising = null
        pausing =
            scope.launch {
                ramp(player.volume, 0f, length)
                finishPause()
            }
        announce(playing = false)
    }

    /** Carries out a pause that is still fading, at once. */
    private fun finishPause() {
        val job = pausing ?: return
        pausing = null
        job.cancel()
        player.pause()
        player.volume = level
    }

    private fun stopFading() {
        val fading = pausing ?: rising ?: return
        pausing = null
        rising = null
        fading.cancel()
        player.volume = level
    }

    /** Makes a seek within the song and brings the sound back up once it plays again. */
    private fun softly(seek: () -> Unit) {
        finishPause()
        if (!choices().softSeek || !player.isPlaying) {
            seek()
            return
        }
        if (rising == null) level = player.volume
        rising?.cancel()
        player.volume = 0f
        seek()
        rising =
            scope.launch {
                var waited = 0L
                while (!player.isPlaying && waited < SEEK_WAIT_MS) {
                    delay(STEP_MS)
                    waited += STEP_MS
                }
                ramp(0f, level, SOFT_SEEK_MS)
            }
    }

    private suspend fun ramp(
        from: Float,
        to: Float,
        lengthMs: Long,
    ) {
        var elapsed = 0L
        while (elapsed < lengthMs) {
            delay(STEP_MS)
            elapsed += STEP_MS
            player.volume = fadeLevel(from, to, elapsed, lengthMs)
        }
        if (rising?.isActive == true && pausing == null) rising = null
    }

    /** Tells listeners of a change the player inside hasn't made, or won't report. */
    private fun announce(playing: Boolean) {
        val events =
            Player.Events(
                FlagSet.Builder()
                    .add(Player.EVENT_PLAY_WHEN_READY_CHANGED)
                    .add(Player.EVENT_IS_PLAYING_CHANGED)
                    .build(),
            )
        for (listener in listeners.toList()) {
            listener.onPlayWhenReadyChanged(playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            listener.onIsPlayingChanged(playing)
            listener.onEvents(this, events)
        }
    }
}
