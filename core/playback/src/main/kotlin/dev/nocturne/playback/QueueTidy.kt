package dev.nocturne.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Paths the library has held while being watched and holds no longer. */
class Departures {
    private var held: Set<String> = emptySet()
    private var gone: Set<String> = emptySet()

    fun see(paths: Set<String>): Set<String> {
        gone = (gone + held) - paths
        held = paths
        return gone
    }
}

/** Queue places to take out, last first, leaving the [playing] one. */
fun placesToDrop(
    queue: List<String?>,
    gone: Set<String>,
    playing: Int?,
): List<Int> = queue.indices.reversed().filter { it != playing && queue[it]?.let(gone::contains) == true }

/**
 * Takes songs that have left the library out of the queue. One that is being
 * played is left to finish, and goes when the next starts.
 */
class QueueTidy(private val player: Player) : Player.Listener {
    private var gone: Set<String> = emptySet()

    /** Watches [library] until cancelled, handing each list on to [also] first. */
    suspend fun follow(
        library: Flow<List<TrackEntity>>,
        also: (List<TrackEntity>) -> Unit,
    ) {
        val departures = Departures()
        library.collect { tracks ->
            also(tracks)
            val left = departures.see(tracks.mapTo(HashSet(), TrackEntity::path))
            withContext(Dispatchers.Main) {
                gone = left
                tidy()
            }
        }
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) = tidy()

    private fun tidy() {
        if (gone.isEmpty()) return
        val queue =
            List(player.mediaItemCount) { player.getMediaItemAt(it).mediaMetadata.extras?.getString(FILE_PATH) }
        val started = player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING
        val playing = player.currentMediaItemIndex.takeIf { player.playWhenReady && started }
        placesToDrop(queue, gone, playing).forEach(player::removeMediaItem)
    }
}
