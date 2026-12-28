package dev.nocturne.playback

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import dev.nocturne.playback.log.EventLog

/** How many songs in a row may fail before we stop working down the queue. */
private const val GIVE_UP_AFTER = 5

/** Whether to try the next song after [failures] in a row. */
internal fun skipsPast(
    failures: Int,
    hasNext: Boolean,
): Boolean = hasNext && failures < GIVE_UP_AFTER

/**
 * A song that can't be played (a format with no decoder, a damaged or missing
 * file) is named and passed over, instead of the music just stopping.
 */
internal class PlayFailures(
    private val context: Context,
    private val player: Player,
) : Player.Listener {
    private var inARow = 0

    override fun onPlayerError(error: PlaybackException) {
        inARow++
        val file = player.currentMediaItem?.localConfiguration?.uri?.let(Uri::getLastPathSegment)
        EventLog.warn("Couldn't play $file", error)
        Toast.makeText(context, "Couldn't play ${file ?: "that song"}", Toast.LENGTH_SHORT).show()
        if (skipsPast(inARow, player.hasNextMediaItem())) {
            player.seekToNextMediaItem()
            player.prepare()
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) inARow = 0
    }
}
