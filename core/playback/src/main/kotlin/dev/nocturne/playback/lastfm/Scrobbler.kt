package dev.nocturne.playback.lastfm

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import dev.nocturne.playback.artistTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Tells Last.fm what [player] plays, when an account is connected. */
class Scrobbler(
    context: Context,
    player: Player,
    private val scope: CoroutineScope,
) {
    private val store = LastFmStore(context)
    private val tags = SongTagReader(context)
    private val sending = Mutex()

    /** What the queue says of each song heard, by its file's path. */
    private val queued = mutableMapOf<String, Map<String, List<String>>>()

    // The tags are only read, and the formats applied, when there is something to send.
    private val tracker =
        ListenTracker(SystemClock::elapsedRealtime, { System.currentTimeMillis() / MS_PER_S }) { heard ->
            val account = connected() ?: return@ListenTracker
            val known = queued[heard.title].orEmpty()
            scope.launch(Dispatchers.IO) {
                written(heard, known, account)?.let {
                    store.queue.add(it)
                    flush()
                }
            }
        }
    private val feed = ListenFeed(player, tracker, listenFor = ::follow, onBegin = ::announce)

    fun start() {
        feed.start()
        flush()
    }

    fun stop() = feed.stop()

    /** Until it is sent, a song is known only by its path. */
    private fun follow(item: MediaItem): Listen? {
        val path = item.localConfiguration?.uri?.path ?: return null
        queued[path] = item.mediaMetadata.tags()
        return Listen("", path, null, 0, 0)
    }

    private suspend fun written(
        heard: Listen,
        known: Map<String, List<String>>,
        account: LastFmAccount,
    ): Listen? {
        val all = tags.read(heard.title, known)
        val listen = listenOf(all, account.formats, account.firstArtistOnly)
        return listen?.copy(durationMs = heard.durationMs, startedAt = heard.startedAt)
    }

    private var announced = false

    /** "Now playing", once for each song. */
    private fun announce(firstTime: Boolean) {
        if (firstTime) announced = false
        val heard = tracker.current
        val account = connected()
        if (heard == null || account == null || announced) return
        announced = true
        val known = queued[heard.title].orEmpty()
        if (account.nowPlaying) {
            scope.launch(Dispatchers.IO) {
                written(heard, known, account)?.let {
                    LastFmApi(account.api).nowPlaying(it, account.sessionKey.orEmpty())
                }
            }
        }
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

private fun MediaMetadata.tags(): Map<String, List<String>> =
    listOf("TITLE" to title, "ARTIST" to artistTag, "ALBUMARTIST" to albumArtist, "ALBUM" to albumTitle)
        .mapNotNull { (name, value) -> value?.toString()?.takeIf(String::isNotBlank)?.let { name to listOf(it) } }
        .toMap()
