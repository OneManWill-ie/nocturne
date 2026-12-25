package dev.nocturne.playback.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A widget's buttons: each press is passed on to the player, starting it if need be. */
class WidgetControls : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val app = context.applicationContext
        // Android holds the next press back until this one is finished, so it is finished at once.
        val pending = goAsync()
        WidgetRemote.scope.launch {
            try {
                withTimeoutOrNull(LIMIT_MS) { WidgetRemote.press(app, intent.action) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val PLAY_PAUSE = "dev.nocturne.widget.PLAY_PAUSE"
        const val NEXT = "dev.nocturne.widget.NEXT"
        const val PREVIOUS = "dev.nocturne.widget.PREVIOUS"

        private const val LIMIT_MS = 8_000L
    }
}
