package dev.nocturne.player.lyrics

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.lyrics.LyricPlace
import dev.nocturne.library.lyrics.LyricSync
import dev.nocturne.library.lyrics.parseLyrics
import dev.nocturne.library.lyrics.replaceKeptLyrics
import dev.nocturne.library.lyrics.shiftLyrics
import dev.nocturne.player.library.RatingSaver
import kotlinx.coroutines.launch
import java.nio.file.Paths

/** What a draft would do to the song once saved. */
enum class DraftKind {
    /** Looked up for a song that had none. */
    Found,

    /** Looked up to take the place of the lyrics it has. */
    Replacement,

    /** Its own lyrics, with their times moved. */
    Retimed,
}

data class LyricDraft(
    val kind: DraftKind,
    /** The words to choose between, as written; one, unless more were found. */
    val candidates: List<String>,
    val index: Int = 0,
    /** Positive for later. */
    val offsetMs: Int = 0,
    /** Where retimed lyrics came from, to be written back there. */
    val place: LyricPlace? = null,
) {
    val text: String get() = shiftLyrics(candidates[index], offsetMs)

    /** The next of those found, at its own times. */
    fun next() = copy(index = (index + 1) % candidates.size, offsetMs = 0)

    fun moved(byMs: Int) = copy(offsetMs = offsetMs + byMs)
}

/**
 * Lyrics on trial: shown over the cover, but not among the music until saved.
 * Those found for a song with none are also kept inside Nocturne, so they are
 * still there next time; the others are forgotten with the app.
 */
object LyricDrafts {
    private val drafts = mutableStateMapOf<String, LyricDraft>()

    /** The song being searched for by hand, so that its page can say so. */
    var searching by mutableStateOf<String?>(null)

    fun of(path: String): LyricDraft? = drafts[path]

    fun drop(path: String) {
        drafts.remove(path)
    }

    fun put(
        path: String,
        draft: LyricDraft,
    ) {
        drafts[path] = draft
    }

    /** Puts [change] to the draft for [path], if there is one. */
    fun change(
        context: Context,
        path: String,
        change: (LyricDraft) -> LyricDraft,
    ) {
        val draft = drafts[path]?.let(change) ?: return
        drafts[path] = draft
        if (draft.kind != DraftKind.Found) return
        val app = context.applicationContext
        // Always the latest, however many taps came while waiting.
        RatingSaver.scope.launch(RatingSaver.writer) { drafts[path]?.let { keep(app, path, it.text) } }
    }

    /** Writes [text] as the looked-up lyrics Nocturne holds for [path]. */
    fun keep(
        context: Context,
        path: String,
        text: String,
    ): Boolean {
        val byWord = parseLyrics(text)?.sync == LyricSync.Words
        val file = replaceKeptLyrics(Paths.get(path), text, byWord, LyricShelf.kept(context)) ?: return false
        LyricShelf.record(context).edit().putString(path, file.toString()).apply()
        return true
    }
}
