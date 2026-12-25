@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import dev.nocturne.library.browse.joinArtists
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.queue.PlaybackState
import dev.nocturne.playback.queue.QueueItem
import dev.nocturne.playback.queue.QueueRepository
import dev.nocturne.playback.queue.RepeatMode
import dev.nocturne.playback.queue.SavedQueue
import dev.nocturne.playback.queue.planRestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Queue persistence glue (spec-queue §3): observes the player's queue state
 * and saves it to Room on every change (plus a position tick while playing);
 * on service start, restores the saved queue (paused). The player IS the
 * queue — this sync mirrors it to disk.
 *
 * Threading: ExoPlayer may only be touched from the main thread, so [scope]
 * must be main-dispatched; Room's suspend DAO moves the I/O off it. Saves
 * are snapshots consumed by one writer in order, so none is torn or dropped.
 * [scope] must outlive the service so the final snapshot gets written.
 */
class PlayerQueueSync(
    private val player: Player,
    private val repository: QueueRepository,
    private val resolveTracks: suspend (List<Long>) -> List<TrackEntity>,
    private val scope: CoroutineScope,
) {
    private class Snapshot(
        /** Null when the track list is unchanged since the last snapshot. */
        val trackIds: List<Long>?,
        val currentIndex: Int,
        val repeatMode: RepeatMode,
        val positionMs: Long,
    )

    private val snapshots = Channel<Snapshot>(Channel.UNLIMITED)
    private var ticker: Job? = null
    private var listChanged = false

    /** False until restore has run: an empty just-started player must not overwrite the saved queue. */
    private var ready = false

    private val listener =
        object : Player.Listener {
            override fun onTimelineChanged(
                timeline: Timeline,
                reason: Int,
            ) {
                if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) listChanged = true
            }

            override fun onEvents(
                player: Player,
                events: Player.Events,
            ) {
                val relevant =
                    events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_POSITION_DISCONTINUITY,
                        Player.EVENT_PLAY_WHEN_READY_CHANGED,
                        Player.EVENT_REPEAT_MODE_CHANGED,
                    )
                if (!ready || !(relevant || listChanged)) return
                save(queueChanged = listChanged)
                listChanged = false
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                ticker?.cancel()
                if (isPlaying) ticker = scope.launch { tick() }
            }
        }

    init {
        player.addListener(listener)
        scope.launch {
            for (snapshot in snapshots) write(snapshot)
        }
    }

    /** Takes a final snapshot; call before releasing the player. */
    fun stop() {
        player.removeListener(listener)
        ticker?.cancel()
        if (ready && player.mediaItemCount > 0) save(queueChanged = false)
        snapshots.close()
    }

    /** Restores the saved queue on service start — paused until the user presses play. */
    suspend fun restore() {
        try {
            repository.restore()?.let { apply(it) }
        } finally {
            ready = true
            listChanged = false
            if (player.mediaItemCount > 0) save(queueChanged = true)
        }
    }

    private suspend fun apply(saved: SavedQueue) {
        val tracks = resolveTracks(saved.trackIds.distinct()).associateBy(TrackEntity::id)
        val plan = planRestore(saved, tracks.keys)
        // Skip if the user started something while we were reading.
        if (plan == null || player.mediaItemCount > 0) return
        val items = plan.trackIds.map { trackToMediaItem(tracks.getValue(it)) }
        player.setMediaItems(items, plan.startIndex, plan.positionMs)
        player.repeatMode = saved.repeatMode.toPlayerRepeatMode()
        // Prepared but not playing, so a plain play() resumes (spec-queue §3).
        player.prepare()
    }

    private suspend fun tick() {
        while (scope.isActive) {
            delay(POSITION_SAVE_MS)
            if (ready) save(queueChanged = false)
        }
    }

    private fun save(queueChanged: Boolean) {
        val ids =
            if (queueChanged) {
                (0 until player.mediaItemCount).mapNotNull { i -> player.getMediaItemAt(i).mediaId.toLongOrNull() }
            } else {
                null
            }
        snapshots.trySend(
            Snapshot(ids, player.currentMediaItemIndex, player.repeatMode.toRepeatMode(), player.currentPosition),
        )
    }

    private suspend fun write(snapshot: Snapshot) {
        val ids = snapshot.trackIds
        if (ids == null) {
            repository.saveCursor(snapshot.currentIndex, snapshot.repeatMode, snapshot.positionMs)
        } else {
            val state = PlaybackState(ids.map(::QueueItem), snapshot.currentIndex, snapshot.repeatMode)
            repository.save(state, snapshot.positionMs)
        }
    }

    private companion object {
        const val POSITION_SAVE_MS = 5_000L
    }
}

private const val ARTIST_TAG = "artist_tag"

/** The artist tag with its names still ';' apart, which [MediaMetadata.artist] no longer has. */
val MediaMetadata.artistTag: String? get() = extras?.getString(ARTIST_TAG) ?: artist?.toString()

/** Shared MediaItem builder for [TrackEntity]. */
fun trackToMediaItem(track: TrackEntity): MediaItem =
    MediaItem.Builder()
        .setMediaId(track.id.toString())
        .setUri(Uri.fromFile(File(track.path)))
        .setMimeType(mimeTypeFor(track.path))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(track.title)
                // The notification and car displays show this one.
                .setArtist(joinArtists(track.artist))
                .setExtras(
                    Bundle().apply {
                        putString(ARTIST_TAG, track.artist)
                        putString(FILE_PATH, track.path)
                    },
                )
                .setAlbumArtist(track.albumArtist)
                .setAlbumTitle(track.album)
                .build(),
        )
        .build()

private fun mimeTypeFor(path: String): String? =
    when (path.substringAfterLast('.').lowercase()) {
        "opus", "ogg", "oga" -> MimeTypes.AUDIO_OGG
        "mp3" -> MimeTypes.AUDIO_MPEG
        "flac" -> MimeTypes.AUDIO_FLAC
        "m4a", "m4b", "mp4" -> MimeTypes.AUDIO_MP4
        else -> null
    }

private fun Int.toRepeatMode(): RepeatMode =
    when (this) {
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        else -> RepeatMode.OFF
    }

private fun RepeatMode.toPlayerRepeatMode(): Int =
    when (this) {
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    }
