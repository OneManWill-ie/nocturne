package dev.nocturne.playback.widget

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dev.nocturne.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A widget's buttons: each connects to the player, starting it if need be, and passes the press on. */
class WidgetControls : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                withTimeoutOrNull(LIMIT_MS) { press(app, intent.action) }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun press(
        context: Context,
        action: String?,
    ) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controller = MediaController.Builder(context, token).buildAsync().ready()
        try {
            // A player just started is still reading its saved queue.
            withTimeoutOrNull(QUEUE_MS) { while (controller.mediaItemCount == 0) delay(STEP_MS) }
            run(controller, action)
            // Held a moment so a player that has just begun can take the foreground.
            delay(SETTLE_MS)
        } finally {
            controller.release()
        }
    }

    private suspend fun ListenableFuture<MediaController>.ready(): MediaController =
        suspendCancellableCoroutine { waiting ->
            addListener(
                { runCatching { get() }.fold(waiting::resume, waiting::resumeWithException) },
                MoreExecutors.directExecutor(),
            )
            waiting.invokeOnCancellation { MediaController.releaseFuture(this) }
        }

    private fun run(
        player: Player,
        action: String?,
    ) {
        when (action) {
            PLAY_PAUSE -> Util.handlePlayPauseButtonAction(player)
            NEXT -> player.seekToNext()
            PREVIOUS -> player.seekToPrevious()
        }
    }

    companion object {
        const val PLAY_PAUSE = "dev.nocturne.widget.PLAY_PAUSE"
        const val NEXT = "dev.nocturne.widget.NEXT"
        const val PREVIOUS = "dev.nocturne.widget.PREVIOUS"

        private const val LIMIT_MS = 8_000L
        private const val QUEUE_MS = 3_000L
        private const val STEP_MS = 50L
        private const val SETTLE_MS = 1_500L
    }
}
