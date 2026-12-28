package dev.nocturne.playback.engine

import android.content.Context
import androidx.media3.common.Player
import dev.nocturne.playback.engine.standard.StandardEngine

/**
 * What decodes and plays the queue. The rest of the app speaks Media3's [Player]
 * and never asks which engine is behind it.
 *
 * Being a [Player] is not all of it; an engine must also:
 * - take audio focus, and pause when headphones are pulled out;
 * - apply [LoudnessBook]'s gain to every song, following changes to it;
 * - run one song into the next without a gap;
 * - keep the processor awake while it plays, screen on or off;
 * - move ten seconds on `seekBack` and `seekForward`;
 * - report a song it can't play as `onPlayerError`, and go on after `prepare`.
 */
internal interface PlayerEngine {
    val player: Player

    /**
     * Stop when the song playing ends, for the sleep timer. The pause is reported
     * with `PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM`.
     */
    var pausesAtEndOfSong: Boolean
}

/** The one place an engine is chosen. */
internal fun playerEngine(
    context: Context,
    loudness: LoudnessBook,
): PlayerEngine = StandardEngine(context, loudness)
