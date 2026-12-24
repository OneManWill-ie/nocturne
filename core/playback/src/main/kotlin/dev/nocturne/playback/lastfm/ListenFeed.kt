package dev.nocturne.playback.lastfm

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player

/** Keeps [tracker] told what [player] is doing. */
class ListenFeed(
    private val player: Player,
    private val tracker: ListenTracker,
    private val listenFor: (MediaItem) -> Listen?,
    /** Each time playing starts or resumes; true the first time for a song. */
    private val onBegin: (firstTime: Boolean) -> Unit = {},
) : Player.Listener {
    private var mediaId: String? = null
    private var begun = false

    fun start() = player.addListener(this)

    fun stop() {
        tracker.start(null)
        player.removeListener(this)
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        val same = mediaItem?.mediaId == mediaId
        val edited = reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
        if (carriesOn(same, edited, player.currentPosition)) return
        mediaId = mediaItem?.mediaId
        begun = false
        tracker.start(mediaItem?.let(listenFor))
        if (player.isPlaying) begin()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) begin() else tracker.pause()
    }

    override fun onEvents(
        player: Player,
        events: Player.Events,
    ) {
        val duration = player.duration
        if (duration != C.TIME_UNSET && player.currentMediaItem?.mediaId == mediaId) tracker.duration(duration)
    }

    private fun begin() {
        tracker.play()
        if (tracker.current == null) return
        onBegin(!begun)
        begun = true
    }
}
