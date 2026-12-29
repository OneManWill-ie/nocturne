package dev.nocturne.player.lyrics

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.KeptLyrics
import dev.nocturne.library.lyrics.LyricPlace
import dev.nocturne.library.lyrics.removeLyrics
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Paths

/**
 * Lyrics looked up on LRCLIB and where they were put, and taking lyrics away.
 */
object LyricShelf {
    /** Counts lyrics added or taken away, so that whatever shows them reads again. */
    var version by mutableIntStateOf(0)
        private set

    /** What can still be taken back although it has been saved. */
    val justSaved = JustSaved()

    fun changed() {
        version++
    }

    fun kept(context: Context) = KeptLyrics(File(context.applicationContext.filesDir, "lyrics_found"))

    /** Each song's path, and the file written for it. */
    internal fun record(context: Context) = context.getSharedPreferences("lyrics_found", Context.MODE_PRIVATE)

    /** Songs not to ask about by themselves just yet, and until when. */
    internal fun missed(context: Context) = context.getSharedPreferences("lyrics_missed", Context.MODE_PRIVATE)

    internal fun leave(
        context: Context,
        path: String,
        until: Long,
    ) {
        missed(context).edit().putLong(path, until).apply()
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

    /**
     * Remembers where [track]'s saved lyrics now are, and has them shown from
     * there; with no [to], they took the place of others and stay.
     */
    internal fun moved(
        context: Context,
        track: TrackEntity,
        to: Written?,
    ) {
        if (to == null) {
            record(context).edit().remove(track.path).apply()
        } else {
            record(context).edit().putString(track.path, to.note).apply()
            justSaved.saved(track.id.toString(), track.path)
        }
        changed()
    }

    /** Takes the looked-up lyrics away, and doesn't fetch them again by itself. */
    suspend fun remove(
        context: Context,
        path: String,
    ) {
        val written = record(context).getString(path, null)?.let(Written::read) ?: return
        if (!withContext(RatingSaver.writer) { written.takeAway(Paths.get(path)) }) return
        forget(context, path)
    }

    /** Takes every lyric from the song; returns those that wouldn't go. */
    suspend fun removeAll(
        context: Context,
        path: String,
    ): List<LyricPlace> {
        val stayed =
            withContext(RatingSaver.writer) {
                kept(context).files(Paths.get(path)).forEach { it.toFile().delete() }
                removeLyrics(Paths.get(path))
            }
        forget(context, path)
        return stayed
    }

    private suspend fun forget(
        context: Context,
        path: String,
    ) {
        record(context).edit().remove(path).apply()
        LyricDrafts.drop(path)
        leave(context, path, Long.MAX_VALUE)
        withContext(Dispatchers.IO) { LyricReading.index(context).forget(path) }
        changed()
    }
}
