package dev.nocturne.playback.log

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player

/** What a player's state number means. */
internal fun stateName(state: Int): String =
    when (state) {
        Player.STATE_IDLE -> "idle"
        Player.STATE_BUFFERING -> "loading"
        Player.STATE_READY -> "ready"
        Player.STATE_ENDED -> "ended"
        else -> "state $state"
    }

/** Why the player went on to another song. */
internal fun transitionName(reason: Int): String =
    when (reason) {
        Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> "the last one ended"
        Player.MEDIA_ITEM_TRANSITION_REASON_SEEK -> "skipped to"
        Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> "repeated"
        else -> "queue changed"
    }

/** Why playing was asked for or stopped. */
internal fun wantName(reason: Int): String =
    when (reason) {
        Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> "asked"
        Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> "another app took the sound"
        Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> "headphones gone"
        Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE -> "remote"
        Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM -> "end of song"
        else -> "reason $reason"
    }

/** Keeps the [EventLog] told of what [player] does. */
internal class PlayerLog(private val player: Player) : Player.Listener {
    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        val name = mediaItem?.localConfiguration?.uri?.lastPathSegment ?: "nothing"
        val place = "${player.currentMediaItemIndex + 1} of ${player.mediaItemCount}"
        EventLog.note("Song $place (${transitionName(reason)}): $name")
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        EventLog.note("Player ${stateName(playbackState)} at ${player.currentPosition} ms")
    }

    override fun onPlayWhenReadyChanged(
        playWhenReady: Boolean,
        reason: Int,
    ) {
        EventLog.note((if (playWhenReady) "Play" else "Pause") + " (${wantName(reason)})")
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        EventLog.note((if (isPlaying) "Heard" else "Silent") + " at ${player.currentPosition} ms")
    }

    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
        EventLog.note("Held back by the system: $playbackSuppressionReason")
    }

    override fun onPlayerError(error: PlaybackException) {
        EventLog.warn("Player error ${error.errorCodeName}", error)
    }
}

/** Notes the screen going on and off until the returned function is called. */
internal fun watchScreen(context: Context): () -> Unit {
    val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                EventLog.note(if (intent.action == Intent.ACTION_SCREEN_OFF) "Screen off" else "Screen on")
            }
        }
    val filter =
        IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
            addAction(Intent.ACTION_SCREEN_ON)
        }
    context.registerReceiver(receiver, filter)
    return { context.unregisterReceiver(receiver) }
}
