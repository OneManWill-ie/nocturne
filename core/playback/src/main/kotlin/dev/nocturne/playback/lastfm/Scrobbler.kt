package dev.nocturne.playback.lastfm

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import dev.nocturne.library.browse.ArtistSeparators
import dev.nocturne.library.browse.splitArtists
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Tells Last.fm what [player] plays, when an account is connected. */
class Scrobbler(
    context: Context,
    private val player: Player,
    private val scope: CoroutineScope,
) : Player.Listener {
    private val store = LastFmStore(context)
    private val separators = ArtistSeparators(context)
    private val sending = Mutex()
    private val tracker =
        ListenTracker(SystemClock::elapsedRealtime, { System.currentTimeMillis() / MS_PER_S }) { listen ->
            if (connected() != null) {
                scope.launch(Dispatchers.IO) {
                    store.queue.add(listen)
                    flush()
                }
            }
        }
    private var mediaId: String? = null
    private var announced = false

    fun start() {
        player.addListener(this)
        flush()
    }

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
        announced = false
        tracker.start(mediaItem?.mediaMetadata?.let { listenOf(it.songTags(separators.load()), store.load().tags) })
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
        val song = tracker.current
        val account = connected()
        if (song == null || account == null || announced) return
        announced = true
        scope.launch(Dispatchers.IO) { LastFmApi(account.api).nowPlaying(song, account.sessionKey.orEmpty()) }
        flush()
    }

    private fun connected(): LastFmAccount? = store.load().takeIf { it.isConnected && it.enabled }

    /** Sends what is waiting, oldest first, for as long as Last.fm takes it. */
    private fun flush() {
        scope.launch(Dispatchers.IO) {
            sending.withLock {
                do {
                    val more = sendOldest()
                } while (more)
            }
        }
    }

    /** True if a batch went and there may be another. */
    private fun sendOldest(): Boolean {
        val account = connected()
        val batch = if (account == null) emptyList() else store.queue.all().take(BATCH)
        if (account == null || batch.isEmpty()) return false
        val reply = LastFmApi(account.api).scrobble(batch, account.sessionKey.orEmpty())
        if (reply is Reply.Refused && reply.code == BAD_SESSION) {
            // Access was withdrawn on the website; the listens wait for a new sign-in.
            store.save(account.copy(sessionKey = null, user = null))
        }
        val done = settled(reply)
        if (done) store.queue.drop(batch.size)
        return done
    }

    /** Whether there's nothing to be gained by sending the same listens again. */
    private fun settled(reply: Reply): Boolean =
        when (reply) {
            is Reply.Ok -> true
            is Reply.Refused -> reply.code in unfixable
            Reply.Unreachable -> false
        }

    private companion object {
        const val BATCH = 50
        const val MS_PER_S = 1000
        const val BAD_SESSION = 9

        /** Errors that are about what was sent: "invalid parameters" and "invalid method". */
        val unfixable = setOf(6, 3)
    }
}

private fun MediaMetadata.songTags(separators: Set<String>): SongTags =
    SongTags(
        title = title?.toString(),
        artist = splitArtists(artist?.toString(), separators),
        albumArtist = splitArtists(albumArtist?.toString(), separators),
        album = albumTitle?.toString(),
    )
