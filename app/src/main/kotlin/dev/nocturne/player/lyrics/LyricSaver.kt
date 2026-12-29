package dev.nocturne.player.lyrics

import android.content.Context
import android.media.MediaScannerConnection
import android.widget.Toast
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.lyrics.LyricPlace
import dev.nocturne.library.lyrics.LyricPreference
import dev.nocturne.library.lyrics.LyricSync
import dev.nocturne.library.lyrics.Uncensored
import dev.nocturne.library.lyrics.lyricPlaces
import dev.nocturne.library.lyrics.parseLyrics
import dev.nocturne.library.lyrics.readLyrics
import dev.nocturne.library.lyrics.replaceLyrics
import dev.nocturne.library.lyrics.rewriteLyrics
import dev.nocturne.library.lyrics.textOf
import dev.nocturne.library.lyrics.uncensor
import dev.nocturne.library.lyrics.unsavedLyrics
import dev.nocturne.library.lyrics.writeLyricFile
import dev.nocturne.library.tags.LyricsTagWriter
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Path
import java.nio.file.Paths

/** Lyrics waiting to be saved. */
class PendingLyrics(
    val kind: DraftKind,
    /** As shown, with any change of timing. */
    val text: String,
    /** Where retimed ones came from. */
    val place: LyricPlace?,
    /** What putting the censored words back would make of them; null when that is off. */
    val uncensored: Uncensored?,
) {
    /** To be saved with its stars left in. */
    fun asWritten() = PendingLyrics(kind, text, place, uncensored = null)
}

/** What became of lyrics asked to be saved; each says so to the user. */
private sealed interface Saved {
    class InTag(val name: String, val words: String) : Saved

    /** [instead] when the tags were wanted and couldn't take them. */
    class InFile(val file: Path, val instead: Boolean) : Saved

    object Nowhere : Saved
}

/** What was saved, and how many of the old lyrics couldn't be taken away. */
private class Outcome(val saved: Saved, val stayed: Int = 0)

/** Puts lyrics on trial into the music: the song's tags, or a file beside it. */
object LyricSaver {
    /** Null when the song has nothing that saving would change. */
    suspend fun pending(
        context: Context,
        track: TrackEntity,
    ): PendingLyrics? =
        withContext(Dispatchers.IO) {
            val settings = LyricStore(context).load()
            val path = Paths.get(track.path)
            val draft = LyricDrafts.of(track.path)
            val words =
                when {
                    draft == null -> unsavedLyrics(path, LyricShelf.kept(context))?.let(::textOf)
                    draft.kind != DraftKind.Found -> draft.text
                    // Found ones count only while the song has none of its own. Not by
                    // way of the kept file, which a nudge may be rewriting.
                    else -> draft.text.takeIf { readLyrics(path, LyricPreference.MostDetailed) == null }
                } ?: return@withContext null
            val kind = draft?.kind ?: DraftKind.Found
            val uncensored = if (settings.restoreWords) uncensor(words, settings.swearList()) else null
            val same =
                kind == DraftKind.Retimed && draft?.offsetMs == 0 && uncensored?.restored.isNullOrEmpty()
            if (same) null else PendingLyrics(kind, words, draft?.place, uncensored)
        }

    /** What saving [pending] would write over or take away. */
    suspend fun replaced(
        track: TrackEntity,
        pending: PendingLyrics,
    ): List<String> =
        withContext(Dispatchers.IO) {
            val places =
                when (pending.kind) {
                    DraftKind.Found -> emptyList()
                    DraftKind.Replacement -> lyricPlaces(Paths.get(track.path))
                    DraftKind.Retimed -> listOfNotNull(pending.place)
                }
            places.map(::describe)
        }

    suspend fun save(
        context: Context,
        track: TrackEntity,
        pending: PendingLyrics,
        toTags: Boolean,
        /** Whether to tell the user, who needn't hear of what saves itself. */
        say: Boolean = true,
    ) {
        val app = context.applicationContext
        val names = LyricStore(app).load().tagNames
        val words = pending.uncensored?.text ?: pending.text
        val path = Paths.get(track.path)
        val sync = parseLyrics(words)?.sync ?: LyricSync.None
        val tag = tagFor(names, sync).takeIf { toTags }
        // The same queue ratings use, so that nothing else is rewriting the file.
        val outcome =
            withContext(RatingSaver.writer) {
                when (pending.kind) {
                    DraftKind.Found -> Outcome(add(app, path, words, sync, tag))
                    DraftKind.Replacement -> replace(path, words, sync, tag)
                    DraftKind.Retimed -> Outcome(rewrite(path, words, sync, pending.place))
                }
            }
        if (outcome.saved != Saved.Nowhere) {
            LyricDrafts.drop(track.path)
            note(app, track, pending.kind, outcome.saved)
        }
        if (say) {
            val message = message(pending.kind, outcome)
            withContext(Dispatchers.Main) { Toast.makeText(app, message, Toast.LENGTH_LONG).show() }
        }
    }

    /** For a song with none: nothing is ever written over. */
    private fun add(
        context: Context,
        track: Path,
        words: String,
        sync: LyricSync,
        tag: String?,
    ): Saved {
        val kept = unsavedLyrics(track, LyricShelf.kept(context)) ?: return Saved.Nowhere
        val saved =
            tag?.takeIf { LyricsTagWriter.write(track, it, words) }?.let { Saved.InTag(it, words) }
                ?: intoFile(track, words, sync, instead = tag != null)
        if (saved != Saved.Nowhere) kept.toFile().delete()
        return saved
    }

    private fun replace(
        track: Path,
        words: String,
        sync: LyricSync,
        tag: String?,
    ): Outcome {
        val done = replaceLyrics(track, words, sync == LyricSync.Words, tag) ?: return Outcome(Saved.Nowhere)
        val saved =
            when (val place = done.place) {
                is LyricPlace.InTag -> Saved.InTag(place.name, words)
                is LyricPlace.InFile -> Saved.InFile(place.file, instead = tag != null)
            }
        return Outcome(saved, done.stayed.size)
    }

    private fun rewrite(
        track: Path,
        words: String,
        sync: LyricSync,
        place: LyricPlace?,
    ): Saved {
        val written = place?.takeIf { rewriteLyrics(track, it, words) }
        return when {
            written is LyricPlace.InTag -> Saved.InTag(written.name, words)
            written is LyricPlace.InFile -> Saved.InFile(written.file, instead = false)
            // Tags that can't be written: a file beside the song still can be.
            place is LyricPlace.InTag -> intoFile(track, words, sync, instead = true)
            else -> Saved.Nowhere
        }
    }

    private fun intoFile(
        track: Path,
        words: String,
        sync: LyricSync,
        instead: Boolean,
    ): Saved = writeLyricFile(track, words, sync == LyricSync.Words)?.let { Saved.InFile(it, instead) } ?: Saved.Nowhere

    private suspend fun note(
        context: Context,
        track: TrackEntity,
        kind: DraftKind,
        saved: Saved,
    ) {
        if (saved is Saved.InTag) LyricStore(context).usedTag(saved.name)
        val written =
            when (saved) {
                is Saved.InFile -> Written.InFile(saved.file.toString())
                is Saved.InTag -> Written.inTag(saved.name, saved.words)
                Saved.Nowhere -> null
            }
        // Only those new to the song can be taken back without loss.
        LyricShelf.moved(context, track, written.takeIf { kind == DraftKind.Found })
        // The file may have been rewritten, as after a rating.
        if (saved is Saved.InTag || kind == DraftKind.Replacement) {
            LibraryDatabase.getInstance(context).dao().setSize(track.id, File(track.path).length())
            MediaScannerConnection.scanFile(context, arrayOf(track.path), null, null)
        }
        // Its date can be kept, and padding can keep its size: the search wouldn't see a change.
        withContext(Dispatchers.IO) { LyricReading.index(context).forget(track.path) }
    }

    private fun message(
        kind: DraftKind,
        outcome: Outcome,
    ): String {
        val what =
            when (val saved = outcome.saved) {
                is Saved.InTag -> "Lyrics saved in the song's ${saved.name} tag"
                is Saved.InFile -> {
                    val name = saved.file.fileName
                    if (saved.instead) "The tags couldn't take them, so saved as $name" else "Lyrics saved as $name"
                }
                Saved.Nowhere ->
                    if (kind == DraftKind.Found) {
                        "Couldn't save the lyrics; they stay inside Nocturne"
                    } else {
                        "Couldn't write the lyrics; the old ones are as they were"
                    }
            }
        return if (outcome.stayed == 0) what else "$what. Some of the old ones couldn't be removed"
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

/** A place as the user would know it. */
internal fun describe(place: LyricPlace): String =
    when (place) {
        is LyricPlace.InFile -> place.file.fileName.toString()
        is LyricPlace.InTag -> "the ${place.name} tag"
    }
