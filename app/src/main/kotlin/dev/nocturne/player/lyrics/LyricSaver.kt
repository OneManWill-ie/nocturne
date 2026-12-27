package dev.nocturne.player.lyrics

import android.content.Context
import android.media.MediaScannerConnection
import android.widget.Toast
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.LyricSync
import dev.nocturne.library.lyrics.parseLyrics
import dev.nocturne.library.lyrics.unsavedLyrics
import dev.nocturne.library.lyrics.writeLyricFile
import dev.nocturne.library.tags.LyricsTagWriter
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Path
import java.nio.file.Paths

/** What became of lyrics asked to be saved; each says so to the user. */
private sealed interface Saved {
    class InTag(val name: String, val words: String) : Saved

    /** [instead] when the tags were wanted and couldn't take them. */
    class InFile(val file: Path, val instead: Boolean) : Saved

    object Nowhere : Saved
}

/** Moves looked-up lyrics from inside Nocturne into the music: the song's tags, or a file beside it. */
object LyricSaver {
    /** Whether [path] has lyrics that were looked up and are still only Nocturne's. */
    suspend fun canSave(
        context: Context,
        path: String,
    ): Boolean = withContext(Dispatchers.IO) { unsavedLyrics(Paths.get(path), LyricShelf.kept(context)) != null }

    suspend fun save(
        context: Context,
        track: TrackEntity,
        toTags: Boolean,
        /** Whether to tell the user, who needn't hear of what saves itself. */
        say: Boolean = true,
    ) {
        val app = context.applicationContext
        val names = LyricStore(app).load().tagNames
        // The same queue ratings use, so that nothing else is rewriting the file.
        val saved = withContext(RatingSaver.writer) { move(app, Paths.get(track.path), toTags, names) } ?: return
        note(app, track, saved)
        if (say) withContext(Dispatchers.Main) { Toast.makeText(app, message(saved), Toast.LENGTH_LONG).show() }
    }

    private fun move(
        context: Context,
        track: Path,
        toTags: Boolean,
        names: LyricTagNames,
    ): Saved? {
        val kept = unsavedLyrics(track, LyricShelf.kept(context))
        val words = kept?.let(::read) ?: return null
        val sync = parseLyrics(words)?.sync ?: LyricSync.None
        val saved =
            (if (toTags) intoTag(track, tagFor(names, sync), words) else null)
                ?: intoFile(track, words, sync == LyricSync.Words, instead = toTags)
        if (saved != Saved.Nowhere) kept.toFile().delete()
        return saved
    }

    private fun intoTag(
        track: Path,
        name: String,
        words: String,
    ): Saved? = if (LyricsTagWriter.write(track, name, words)) Saved.InTag(name, words) else null

    private fun intoFile(
        track: Path,
        words: String,
        wordByWord: Boolean,
        instead: Boolean,
    ): Saved = writeLyricFile(track, words, wordByWord)?.let { Saved.InFile(it, instead) } ?: Saved.Nowhere

    private fun read(file: Path): String? =
        try {
            file.toFile().readText()
        } catch (ignored: IOException) {
            null
        }

    private suspend fun note(
        context: Context,
        track: TrackEntity,
        saved: Saved,
    ) {
        when (saved) {
            is Saved.InFile -> LyricShelf.moved(context, track.path, Written.InFile(saved.file.toString()))
            is Saved.InTag -> {
                LyricStore(context).usedTag(saved.name)
                LyricShelf.moved(context, track.path, Written.inTag(saved.name, saved.words))
                // The file has been rewritten, as after a rating.
                LibraryDatabase.getInstance(context).dao().setSize(track.id, File(track.path).length())
                MediaScannerConnection.scanFile(context, arrayOf(track.path), null, null)
            }
            Saved.Nowhere -> return
        }
        // Its date is kept, and padding can keep its size: the search wouldn't see a change.
        withContext(Dispatchers.IO) { LyricReading.index(context).forget(track.path) }
    }

    private fun message(saved: Saved): String =
        when (saved) {
            is Saved.InTag -> "Lyrics saved in the song's ${saved.name} tag"
            is Saved.InFile -> {
                val name = saved.file.fileName
                if (saved.instead) "The tags couldn't take them, so saved as $name" else "Lyrics saved as $name"
            }
            Saved.Nowhere -> "Couldn't save the lyrics; they stay inside Nocturne"
        }

    private fun tagFor(
        names: LyricTagNames,
        sync: LyricSync,
    ): String {
        val usual = LyricTagNames()
        val (chosen, fallback) =
            when (sync) {
                LyricSync.None -> names.plain to usual.plain
                LyricSync.Lines -> names.lines to usual.lines
                LyricSync.Words -> names.words to usual.words
            }
        // A Vorbis name is printable ASCII with no "=".
        return chosen.trim().filter { it in ' '..'}' && it != '=' }.ifEmpty { fallback }
    }
}
