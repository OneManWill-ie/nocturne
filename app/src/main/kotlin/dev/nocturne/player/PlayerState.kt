package dev.nocturne.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import dev.nocturne.library.browse.artistMark
import dev.nocturne.library.browse.joinArtists
import dev.nocturne.playback.artistTag
import dev.nocturne.playback.queueIds
import kotlinx.coroutines.delay

/** What the UI shows about the session, as one observable value. */
data class NowPlaying(
    val mediaId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val isPlaying: Boolean = false,
    val hasQueue: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val index: Int = 0,
    val queueSize: Int = 0,
    /** Bumps only when the queued tracks or their order change. */
    val queueVersion: Int = 0,
)

private fun Player.nowPlaying(queueVersion: Int) =
    NowPlaying(
        mediaId = currentMediaItem?.mediaId,
        title = currentMediaItem?.mediaMetadata?.title?.toString(),
        artist = currentMediaItem?.mediaMetadata?.artistTag,
        album = currentMediaItem?.mediaMetadata?.albumTitle?.toString(),
        isPlaying = isPlaying,
        hasQueue = mediaItemCount > 0,
        repeatMode = repeatMode,
        index = currentMediaItemIndex,
        queueSize = mediaItemCount,
        queueVersion = queueVersion,
    )

@Composable
fun rememberNowPlaying(player: Player?): NowPlaying {
    var nowPlaying by remember { mutableStateOf(NowPlaying()) }
    DisposableEffect(player) {
        var queued = player?.queueIds()
        var version = 0
        var listChanged = false
        val listener =
            object : Player.Listener {
                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    // Timelines also change when a duration is learnt; that is not a queue change.
                    if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) listChanged = true
                }

                override fun onEvents(
                    player: Player,
                    events: Player.Events,
                ) {
                    if (listChanged) {
                        listChanged = false
                        val ids = player.queueIds()
                        if (ids != queued) {
                            queued = ids
                            version++
                        }
                    }
                    nowPlaying = player.nowPlaying(version)
                }
            }
        player?.addListener(listener)
        nowPlaying = player?.nowPlaying(version) ?: NowPlaying()
        onDispose { player?.removeListener(listener) }
    }
    return nowPlaying
}

data class Progress(val positionMs: Long, val durationMs: Long) {
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

private const val POLL_MS = 250L

/** Playback position, polled because the player has no position callback. */
@Composable
fun rememberProgress(player: Player?): Progress {
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    LaunchedEffect(player) {
        while (true) {
            position = player?.currentPosition ?: 0L
            duration = player?.duration?.coerceAtLeast(0L) ?: 0L
            delay(POLL_MS)
        }
    }
    return Progress(position, duration)
}

fun formatTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / MS_PER_SECOND
    val seconds = (totalSeconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')
    return "${totalSeconds / SECONDS_PER_MINUTE}:$seconds"
}

/** [artistMark], held where Compose notices it change. */
var shownArtistMark by mutableStateOf(artistMark)

/** Multi-artist tags arrive as "A;B". */
fun displayArtist(artist: String?): String = joinArtists(artist, shownArtistMark) ?: "Unknown artist"

private const val MS_PER_SECOND = 1000L
private const val SECONDS_PER_MINUTE = 60L
