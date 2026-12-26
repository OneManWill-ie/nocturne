package dev.nocturne.playback.sleep

import android.os.SystemClock
import androidx.media3.common.Player
import dev.nocturne.playback.engine.PlayerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Carries the [SleepTimer] out on the player. */
internal class SleepDriver(
    private val engine: PlayerEngine,
    scope: CoroutineScope,
) : Player.Listener {
    private val player = engine.player
    private val job =
        scope.launch {
            SleepTimer.running.collectLatest { sleep ->
                // A changed or cancelled timer leaves nothing of the last one behind.
                engine.pausesAtEndOfSong = false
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
                    engine.pausesAtEndOfSong = true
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
        if (playbackState == Player.STATE_ENDED && engine.pausesAtEndOfSong) SleepTimer.cancel()
    }

    fun stop() {
        player.removeListener(this)
        job.cancel()
        SleepTimer.cancel()
    }
}
