@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import android.content.Intent
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import androidx.media3.common.Player
import androidx.media3.common.util.Util
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val WINDOW_MS = 450L
private const val MOST_PRESSES = 3

/** Counts presses that follow one another, and reports each run of them once. */
internal class PressCounter(
    private val scope: CoroutineScope,
    private val act: (Int) -> Unit,
) {
    private var presses = 0
    private var waiting: Job? = null

    fun press() {
        presses++
        waiting?.cancel()
        waiting = null
        if (presses >= MOST_PRESSES) {
            report()
        } else {
            waiting =
                scope.launch {
                    delay(WINDOW_MS)
                    report()
                }
        }
    }

    private fun report() {
        val count = presses
        presses = 0
        waiting = null
        act(count)
    }
}

/** A headset's one button: play or pause, or twice for next and three times for previous. */
internal class HeadsetButton(
    scope: CoroutineScope,
    private val player: Player,
    private val enabled: () -> Boolean,
) {
    private val counter =
        PressCounter(scope) { presses ->
            when (presses) {
                1 -> Util.handlePlayPauseButtonAction(player)
                2 -> player.seekToNext()
                else -> player.seekToPrevious()
            }
        }

    /** True when [intent] was that button, and so is dealt with here. */
    fun take(intent: Intent): Boolean {
        val event = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        val one = event?.keyCode == KeyEvent.KEYCODE_HEADSETHOOK || event?.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        if (!one || !enabled()) return false
        if (event?.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) counter.press()
        return true
    }
}
