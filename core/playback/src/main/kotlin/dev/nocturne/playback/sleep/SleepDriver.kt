@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.sleep

import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Carries the [SleepTimer] out on the player. */
class SleepDriver(
    private val player: ExoPlayer,
    scope: CoroutineScope,
) : Player.Listener {
    private val job =
        scope.launch {
            SleepTimer.running.collectLatest { sleep ->
                // A changed or cancelled timer leaves nothing of the last one behind.
                player.pauseAtEndOfMediaItems = false
                player.volume = 1f
                if (sleep != null) carryOut(sleep)
            }
        }

    init {
        player.addListener(this)
    }

    private suspend fun carryOut(sleep: Sleep) {
        while (true) {
            val now = SystemClock.elapsedRealtime()
            when (sleep.step(now)) {
                SleepStep.Wait -> {
                    player.volume = sleep.volume(now)
                    delay(sleep.waitMs(now))
                }
                SleepStep.StopAfterSong -> {
                    player.volume = 1f
                    player.pauseAtEndOfMediaItems = true
                    return
                }
                SleepStep.StopNow -> {
                    player.pause()
                    SleepTimer.cancel()
                    return
                }
            }
        }
    }

    override fun onPlayWhenReadyChanged(
        playWhenReady: Boolean,
        reason: Int,
    ) {
        if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) SleepTimer.cancel()
    }

    /** The last song of the queue ends without a next one to pause before. */
    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED && player.pauseAtEndOfMediaItems) SleepTimer.cancel()
    }

    fun stop() {
        player.removeListener(this)
        job.cancel()
        SleepTimer.cancel()
    }
}
