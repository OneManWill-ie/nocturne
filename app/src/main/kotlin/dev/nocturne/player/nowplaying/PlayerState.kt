package dev.nocturne.player.nowplaying

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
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

/**
 * Whether the button should offer to pause. Sound stops for a moment while the
 * next song loads, which is not the user stopping it.
 */
fun meantToPlay(
    playWhenReady: Boolean,
    state: Int,
    suppression: Int,
): Boolean =
    playWhenReady &&
        state != Player.STATE_IDLE &&
        state != Player.STATE_ENDED &&
        suppression == Player.PLAYBACK_SUPPRESSION_REASON_NONE

private fun Player.nowPlaying(queueVersion: Int) =
    NowPlaying(
        mediaId = currentMediaItem?.mediaId,
        title = currentMediaItem?.mediaMetadata?.title?.toString(),
        artist = currentMediaItem?.mediaMetadata?.artistTag,
        album = currentMediaItem?.mediaMetadata?.albumTitle?.toString(),
        isPlaying = meantToPlay(playWhenReady, playbackState, playbackSuppressionReason),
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
private const val FRAME_MS = 16L

/** How long to wait between reads so that a bar [widthPx] wide moves about a pixel at a time. */
fun pollEvery(
    durationMs: Long,
    widthPx: Int,
): Long = if (durationMs <= 0 || widthPx <= 0) POLL_MS else (durationMs / widthPx).coerceIn(FRAME_MS, POLL_MS)

/**
 * Playback position, polled because the player has no position callback. Given
 * the width of the bar that shows it, short songs are read often enough to glide.
 */
@Composable
fun rememberProgressState(
    player: Player?,
    widthPx: Int = 0,
): State<Progress> {
    // Read at once: a bar laid out afresh, as on turning the phone, mustn't start at nothing.
    val progress = remember { mutableStateOf(player.progressNow()) }
    // A seek shows at once: until the next poll the bar would jump back to where it was.
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    val length = player?.duration?.coerceAtLeast(0L) ?: 0L
                    progress.value = Progress(newPosition.positionMs, length)
                }
            }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }
    LaunchedEffect(player, widthPx) {
        while (true) {
            val now = player.progressNow()
            progress.value = now
            delay(if (player?.isPlaying == true) pollEvery(now.durationMs, widthPx) else POLL_MS)
        }
    }
    return progress
}

private fun Player?.progressNow() = Progress(this?.currentPosition ?: 0L, this?.duration?.coerceAtLeast(0L) ?: 0L)

@Composable
fun rememberProgress(player: Player?): Progress = rememberProgressState(player).value

/** For a bar across the screen, which is as wide as any of them gets. */
@Composable
fun rememberBarProgress(player: Player?): State<Progress> {
    val width = LocalConfiguration.current.screenWidthDp.dp
    return rememberProgressState(player, with(LocalDensity.current) { width.roundToPx() })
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
