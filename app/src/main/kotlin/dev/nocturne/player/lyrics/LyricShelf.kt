package dev.nocturne.player.lyrics

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.KeptLyrics
import dev.nocturne.library.lyrics.readLyrics
import dev.nocturne.library.lyrics.saveFoundLyrics
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.library.online.LyricsAnswer
import dev.nocturne.library.online.LyricsLookup
import dev.nocturne.library.online.LyricsQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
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
                    is LyricsAnswer.Found -> keep(context, track.path, answer)
                    LyricsAnswer.None -> {
                        leave(context, track.path, System.currentTimeMillis() + ASK_AGAIN_MS)
                        Finding.Nothing
                    }
                    LyricsAnswer.Unreachable -> Finding.Unreachable
                }
            }
        }

    private fun keep(
        context: Context,
        path: String,
        found: LyricsAnswer.Found,
    ): Finding {
        val beside = LyricStore(context).load().saveBeside
        val file = saveFoundLyrics(Paths.get(path), found.text, found.wordByWord, beside, kept(context))
        if (file != null) record(context).edit().putString(path, file.toString()).apply()
        // Also when nothing was written, as the song may have gained lyrics meanwhile.
        version++
        return if (file != null) Finding.Saved else Finding.Nothing
    }

    /** Whether the song has a file that was looked up, and can be taken away. */
    fun isFound(
        context: Context,
        path: String,
    ): Boolean = record(context).getString(path, null)?.let { File(it).isFile } == true

    /** Takes the looked-up file away, and doesn't fetch it again by itself. */
    fun remove(
        context: Context,
        path: String,
    ) {
        val file = record(context).getString(path, null) ?: return
        try {
            Files.deleteIfExists(Paths.get(file))
        } catch (ignored: IOException) {
            return
        }
        record(context).edit().remove(path).apply()
        leave(context, path, Long.MAX_VALUE)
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
