package dev.nocturne.player.lyrics

import android.content.Context
import android.widget.Toast
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.parseLyrics
import dev.nocturne.library.lyrics.readLyrics
import dev.nocturne.library.lyrics.shownLyrics
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.library.online.LyricsLookup
import dev.nocturne.library.online.LyricsQuery
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.file.Paths

/** What came of asking for a song's lyrics. */
enum class Finding { Shown, NothingNew, Nothing, Unreachable }

/** Asking LRCLIB after a song's lyrics, and putting what comes back on trial. */
object LyricSearch {
    // One question at a time: the site asks for that of anyone with several.
    private val turn = Mutex()

    /** Whether there are none, and it is worth asking without being told to. */
    suspend fun wanted(
        context: Context,
        path: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val preference = LyricStore(context).load().preference
            System.currentTimeMillis() >= LyricShelf.missed(context).getLong(path, 0L) &&
                readLyrics(Paths.get(path), preference, LyricShelf.kept(context)) == null
        }

    /** For a song with no lyrics: what is found is kept for it. */
    suspend fun find(
        context: Context,
        track: TrackEntity,
        durationMs: Long,
    ): Finding = lookUp(context, track, durationMs, byHand = false)

    /**
     * Asked for from the menu, whatever the song has already. Says how it went,
     * as the lyrics may not be in sight.
     */
    fun search(
        context: Context,
        track: TrackEntity,
        durationMs: Long,
    ) {
        val app = context.applicationContext
        val store = LyricStore(app)
        store.save(store.load().copy(shown = true))
        LyricDrafts.searching = track.path
        RatingSaver.scope.launch {
            val came = lookUp(app, track, durationMs, byHand = true)
            if (LyricDrafts.searching == track.path) LyricDrafts.searching = null
            said(came)?.let { Toast.makeText(app, it, Toast.LENGTH_LONG).show() }
        }
    }

    private fun said(came: Finding): String? =
        when (came) {
            Finding.Shown -> null
            Finding.NothingNew -> "LRCLIB only has the lyrics you've got"
            Finding.Nothing -> "LRCLIB has none for this song"
            Finding.Unreachable -> "Couldn't reach LRCLIB"
        }

    private suspend fun lookUp(
        context: Context,
        track: TrackEntity,
        durationMs: Long,
        byHand: Boolean,
    ): Finding =
        turn.withLock {
            withContext(Dispatchers.IO) {
                val artist = track.artist.orEmpty().substringBefore(';').trim()
                val query = LyricsQuery(track.title, artist, track.album, durationMs)
                // By hand, ones that run a little differently are worth seeing: they can be retimed.
                val found =
                    if (byHand) {
                        LyricsLookup(HttpWeb).all(query, FURTHER_MS)
                    } else {
                        LyricsLookup(HttpWeb).all(query)
                    }
                when {
                    found == null -> Finding.Unreachable
                    found.isEmpty() -> {
                        LyricShelf.leave(context, track.path, System.currentTimeMillis() + ASK_AGAIN_MS)
                        Finding.Nothing
                    }
                    else -> offer(context, track, found.map { it.text }, byHand)
                }
            }
        }

    private suspend fun offer(
        context: Context,
        track: TrackEntity,
        found: List<String>,
        byHand: Boolean,
    ): Finding {
        // Words come before a mark saying there are none.
        val words = found.filter { parseLyrics(it)?.instrumental == false }.ifEmpty { found }.take(MOST)
        val own = shownLyrics(Paths.get(track.path), LyricStore(context).load().preference)
        return when {
            own == null -> keepNew(context, track, words)
            // Gained lyrics while being asked after by itself.
            !byHand -> Finding.Nothing
            else -> propose(track, words, own.text)
        }
    }

    /** Puts what was found on trial against the lyrics the song [has]. */
    private fun propose(
        track: TrackEntity,
        words: List<String>,
        has: String,
    ): Finding {
        val current = parseLyrics(has)
        val fresh = words.filter { parseLyrics(it) != current }
        if (fresh.isEmpty()) return Finding.NothingNew
        LyricDrafts.put(track.path, LyricDraft(DraftKind.Replacement, fresh))
        return Finding.Shown
    }

    private suspend fun keepNew(
        context: Context,
        track: TrackEntity,
        words: List<String>,
    ): Finding {
        val path = track.path
        val draft = LyricDraft(DraftKind.Found, words)
        val written = LyricDrafts.keep(context, path, draft.text)
        if (written) LyricDrafts.put(path, draft)
        // Also when nothing was written, so whatever shows lyrics reads again.
        LyricShelf.changed()
        if (!written) return Finding.Nothing
        autoSave(context, track)
        return Finding.Shown
    }

    /** Words hidden by stars wait to be saved by hand, so that the change is seen first. */
    private suspend fun autoSave(
        context: Context,
        track: TrackEntity,
    ) {
        val settings = LyricStore(context).load()
        if (!settings.autoSave || settings.saveAs == LyricSaveAs.Ask) return
        val pending = LyricSaver.pending(context, track)
        if (pending != null && pending.uncensored?.restored.isNullOrEmpty()) {
            LyricSaver.save(context, track, pending, toTags = settings.saveAs == LyricSaveAs.Tags, say = false)
        }
    }

    private const val FURTHER_MS = 10_000L
    private const val MOST = 10
    private const val ASK_AGAIN_MS = 30L * 24 * 60 * 60 * 1000
}
