@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@file:Suppress("MatchingDeclarationName") // undo and the other queue helpers

package dev.nocturne.player.queue

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.queue.QueueHistory
import dev.nocturne.playback.queue.QueueShot
import dev.nocturne.playback.queueIds
import dev.nocturne.playback.trackToMediaItem

/**
 * The queue's undo and redo (spec-queue §2): every change the app makes is noted
 * first. It lives for the process, not across restarts.
 */
object QueueUndo {
    private val history = QueueHistory()
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    /** Call before changing the queue; [replaced] when a new list takes its place. */
    fun note(
        player: Player,
        replaced: Boolean = false,
    ) {
        shot(player)?.let { history.record(it.copy(replaced = replaced)) }
        refresh()
    }

    fun undo(
        player: Player,
        byId: Map<String, TrackEntity>,
    ) = step(player, byId, history::undo)

    fun redo(
        player: Player,
        byId: Map<String, TrackEntity>,
    ) = step(player, byId, history::redo)

    private fun step(
        player: Player,
        byId: Map<String, TrackEntity>,
        move: (QueueShot) -> QueueShot?,
    ) {
        val now = shot(player)
        val target = now?.let(move)?.without { byId[it.toString()] == null }
        if (now != null && target != null && target.ids.isNotEmpty()) {
            restore(player, target, now.keptRow(target), target.ids.mapNotNull { byId[it.toString()] })
        }
        refresh()
    }

    /** Where the playing song stays put, it is left alone and the rest changed around it. */
    private fun restore(
        player: Player,
        target: QueueShot,
        kept: Int?,
        tracks: List<TrackEntity>,
    ) {
        val items = tracks.map(::trackToMediaItem)
        val current = player.currentMediaItemIndex
        if (kept != null) {
            player.replaceMediaItems(current + 1, player.mediaItemCount, items.subList(kept + 1, items.size))
            player.replaceMediaItems(0, current, items.subList(0, kept))
        } else {
            player.setMediaItems(items, target.index, target.positionMs)
            player.prepare()
        }
    }

    private fun refresh() {
        canUndo = history.canUndo
        canRedo = history.canRedo
    }

    private fun shot(player: Player): QueueShot? =
        player.queueIds().takeIf { it.isNotEmpty() }
            ?.let { QueueShot(it, player.currentMediaItemIndex, player.currentPosition) }
}

/** Replaces the queue with [tracks] and plays from [index]. */
fun Player.playAll(
    tracks: List<TrackEntity>,
    index: Int,
) {
    QueueUndo.note(this, replaced = true)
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
