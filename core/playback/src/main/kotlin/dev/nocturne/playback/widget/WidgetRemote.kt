package dev.nocturne.playback.widget

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.Player
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dev.nocturne.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val QUEUE_MS = 3_000L
private const val START_MS = 2_000L
private const val SETTLE_MS = 500L
private const val STEP_MS = 50L
private const val IDLE_MS = 10_000L

/**
 * How long a press is held once passed on, so that a player only just woken or
 * started can settle. A skip on a player already connected is not held at all.
 */
internal fun holdMs(
    starting: Boolean,
    fresh: Boolean,
): Long = if (starting || fresh) SETTLE_MS else 0

/** One connection to the player, shared by a run of presses and let go once they stop. */
internal object WidgetRemote {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var connection: ListenableFuture<MediaController>? = null
    private var letGo: Job? = null

    suspend fun press(
        context: Context,
        action: String?,
    ) {
        letGo?.cancel()
        try {
            val kept = kept()
            val player = kept ?: connect(context)
            val fresh = kept == null
            // A player just started is still reading its saved queue.
            if (fresh) withTimeoutOrNull(QUEUE_MS) { while (player.mediaItemCount == 0) delay(STEP_MS) }
            val starting = action == WidgetControls.PLAY_PAUSE && Util.shouldShowPlayButton(player)
            run(player, action)
            // It has to be playing, and so in the foreground, before the press is let go of.
            if (starting) withTimeoutOrNull(START_MS) { while (!player.isPlaying) delay(STEP_MS) }
            delay(holdMs(starting, fresh))
        } finally {
            letGo =
                scope.launch {
                    delay(IDLE_MS)
                    drop()
                }
        }
    }

    /** The last press's connection, if it is still good. */
    private fun kept(): MediaController? {
        val future = connection ?: return null
        val player = if (future.isDone) runCatching { future.get() }.getOrNull() else null
        val good = player?.takeIf { it.isConnected }
        if (good == null) drop()
        return good
    }

    private suspend fun connect(context: Context): MediaController {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        connection = future
        return future.ready()
    }

    private fun drop() {
        connection?.let(MediaController::releaseFuture)
        connection = null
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
            WidgetControls.PLAY_PAUSE -> Util.handlePlayPauseButtonAction(player)
            WidgetControls.NEXT -> player.seekToNext()
            WidgetControls.PREVIOUS -> player.seekToPrevious()
        }
    }
}
