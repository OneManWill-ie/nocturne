@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@file:Suppress("MatchingDeclarationName") // the undo slot and the other queue helpers

package dev.nocturne.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.queueIds
import dev.nocturne.playback.trackToMediaItem

/**
 * The one-deep "previous queue" slot (spec-queue §2): filled when a new list
 * replaces the queue; restoring swaps, so restoring twice returns. It lives
 * for the process, not across restarts.
 */
object QueueUndo {
    private class Saved(val ids: List<Long>, val index: Int, val positionMs: Long)

    private var slot: Saved? = null
    var isAvailable by mutableStateOf(false)
        private set

    fun stash(player: Player) {
        capture(player)?.let {
            slot = it
            isAvailable = true
        }
    }

    fun restore(
        player: Player,
        byId: Map<String, TrackEntity>,
    ) {
        val previous = slot ?: return
        val tracks = previous.ids.mapNotNull { byId[it.toString()] }
        if (tracks.isEmpty()) return
        slot = capture(player) ?: previous
        val index = previous.index.coerceIn(0, tracks.lastIndex)
        player.setMediaItems(tracks.map(::trackToMediaItem), index, previous.positionMs)
        player.prepare()
    }

    private fun capture(player: Player): Saved? =
        player.queueIds().takeIf { it.isNotEmpty() }
            ?.let { Saved(it, player.currentMediaItemIndex, player.currentPosition) }
}

/** Replaces the queue with [tracks] and plays from [index]. */
fun Player.playAll(
    tracks: List<TrackEntity>,
    index: Int,
) {
    QueueUndo.stash(this)
    setMediaItems(tracks.map(::trackToMediaItem), index, 0L)
    prepare()
    play()
}

/**
 * Row keys that survive moves and removals even when a track is queued twice:
 * the id plus which occurrence of it this is.
 */
fun queueKeys(mediaIds: List<String>): List<String> {
    val seen = HashMap<String, Int>()
    return mediaIds.map { id ->
        val occurrence = seen.getOrDefault(id, 0)
        seen[id] = occurrence + 1
        "$id#$occurrence"
    }
}
