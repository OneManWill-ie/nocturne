package dev.nocturne.player.lyrics

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.KeptLyrics
import dev.nocturne.library.lyrics.keepFoundLyrics
import dev.nocturne.library.lyrics.readLyrics
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.library.online.LyricsAnswer
import dev.nocturne.library.online.LyricsLookup
import dev.nocturne.library.online.LyricsQuery
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Paths

/** What came of asking for a song's lyrics. */
enum class Finding { Saved, Nothing, Unreachable }

/**
 * Lyrics looked up on LRCLIB: asking for them, where they were put, and taking
 * them away again.
 */
object LyricShelf {
    /** Counts lyrics added or taken away, so that whatever shows them reads again. */
    var version by mutableIntStateOf(0)
        private set

    /** What can still be taken back although it has been saved. */
    val justSaved = JustSaved()

    // One question at a time: the site asks for that of anyone with several.
    private val turn = Mutex()

    fun kept(context: Context) = KeptLyrics(File(context.applicationContext.filesDir, "lyrics_found"))

    /** Each song's path, and the file written for it. */
    private fun record(context: Context) = context.getSharedPreferences("lyrics_found", Context.MODE_PRIVATE)

    /** Songs not to ask about by themselves just yet, and until when. */
    private fun missed(context: Context) = context.getSharedPreferences("lyrics_missed", Context.MODE_PRIVATE)

    /** Whether there are none, and it is worth asking without being told to. */
    suspend fun wanted(
        context: Context,
        path: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val preference = LyricStore(context).load().preference
            System.currentTimeMillis() >= missed(context).getLong(path, 0L) &&
                readLyrics(Paths.get(path), preference, kept(context)) == null
        }

    suspend fun find(
        context: Context,
        track: TrackEntity,
        durationMs: Long,
    ): Finding =
        turn.withLock {
            withContext(Dispatchers.IO) {
                val artist = track.artist.orEmpty().substringBefore(';').trim()
                val query = LyricsQuery(track.title, artist, track.album, durationMs)
                when (val answer = LyricsLookup(HttpWeb).find(query)) {
                    is LyricsAnswer.Found -> keep(context, track, answer)
                    LyricsAnswer.None -> {
                        leave(context, track.path, System.currentTimeMillis() + ASK_AGAIN_MS)
                        Finding.Nothing
                    }
                    LyricsAnswer.Unreachable -> Finding.Unreachable
                }
            }
        }

    private suspend fun keep(
        context: Context,
        track: TrackEntity,
        found: LyricsAnswer.Found,
    ): Finding {
        val path = track.path
        val file = keepFoundLyrics(Paths.get(path), found.text, found.wordByWord, kept(context))
        if (file != null) record(context).edit().putString(path, file.toString()).apply()
        // Also when nothing was written, as the song may have gained lyrics meanwhile.
        version++
        if (file == null) return Finding.Nothing
        val settings = LyricStore(context).load()
        if (settings.autoSave && settings.saveAs != LyricSaveAs.Ask) {
            LyricSaver.save(context, track, toTags = settings.saveAs == LyricSaveAs.Tags, say = false)
        }
        return Finding.Saved
    }

    /**
     * Whether the song has lyrics that were looked up and can be taken away:
     * those still only Nocturne's, and those saved since the song came on.
     */
    fun isFound(
        context: Context,
        path: String,
    ): Boolean {
        val written = record(context).getString(path, null)?.let(Written::read) ?: return false
        val unsaved = written is Written.InFile && kept(context).holds(Paths.get(written.path))
        return (unsaved || justSaved.holds(path)) && written.isThere
    }

    /** Remembers where [track]'s saved lyrics now are, and has them shown from there. */
    internal fun moved(
        context: Context,
        track: TrackEntity,
        to: Written,
    ) {
        record(context).edit().putString(track.path, to.note).apply()
        justSaved.saved(track.id.toString(), track.path)
        version++
    }

    /** Takes the looked-up lyrics away, and doesn't fetch them again by itself. */
    suspend fun remove(
        context: Context,
        path: String,
    ) {
        val written = record(context).getString(path, null)?.let(Written::read) ?: return
        if (!withContext(RatingSaver.writer) { written.takeAway(Paths.get(path)) }) return
        record(context).edit().remove(path).apply()
        leave(context, path, Long.MAX_VALUE)
        LyricReading.index(context).forget(path)
        version++
    }

    private fun leave(
        context: Context,
        path: String,
        until: Long,
    ) {
        missed(context).edit().putLong(path, until).apply()
    }

    private const val ASK_AGAIN_MS = 30L * 24 * 60 * 60 * 1000
}
