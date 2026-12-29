package dev.nocturne.library.online

import kotlin.math.abs

/** What is known of a song when asking after its lyrics. */
data class LyricsQuery(
    val title: String,
    /** The first of its artists. */
    val artist: String,
    val album: String?,
    val durationMs: Long,
)

sealed interface LyricsAnswer {
    /** As a .lrc file would hold them, or a .elrc when [wordByWord]. */
    data class Found(val text: String, val wordByWord: Boolean = false) : LyricsAnswer

    data object None : LyricsAnswer

    data object Unreachable : LyricsAnswer
}

/**
 * Finds a song's lyrics on LRCLIB. A record counts only if its title and artist
 * are the song's and it runs as long, give or take two seconds: the timing of
 * another version would be wrong.
 */
class LyricsLookup(private val web: Web) {
    fun find(song: LyricsQuery): LyricsAnswer {
        val found = all(song) ?: return LyricsAnswer.Unreachable
        return found.firstOrNull() ?: LyricsAnswer.None
    }

    /**
     * Every different set of words that fits, best first; null if LRCLIB can't
     * be reached. With [furtherMs] above two seconds, ones that run that much
     * longer or shorter follow those that fit properly.
     */
    fun all(
        song: LyricsQuery,
        furtherMs: Long = MOST_APART_MS,
    ): List<LyricsAnswer.Found>? {
        var found: List<LyricsAnswer.Found>? = emptyList()
        val titles = listOf(song.title, unfeatured(song.title)).distinct().iterator()
        // The second asking, without its guests, only if the first found nothing.
        while (found?.isEmpty() == true && titles.hasNext()) found = asked(titles.next(), song, furtherMs)
        return found
    }

    private fun asked(
        title: String,
        song: LyricsQuery,
        furtherMs: Long,
    ): List<LyricsAnswer.Found>? {
        val body = web.get("$SEARCH?track_name=${encoded(title)}&artist_name=${encoded(song.artist)}")
        return body?.let { ranked(Json.parse(it.decodeToString()).list, song, furtherMs) }
    }

    /** The most finely timed of the records that fit, the song's own album first among equals. */
    private fun ranked(
        records: List<Json>,
        song: LyricsQuery,
        furtherMs: Long,
    ): List<LyricsAnswer.Found> {
        val order =
            compareBy<Pair<Json, LyricsAnswer.Found>>(
                { apart(it.first, song) > MOST_APART_MS },
                { rank(it.second) },
                { plain(it.first["albumName"].string.orEmpty()) != plain(song.album.orEmpty()) },
                { apart(it.first, song) },
            )
        return records
            .filter { apart(it, song) <= furtherMs && fits(it, song) }
            .mapNotNull { record -> lyricsOf(record)?.let { record to it } }
            .sortedWith(order)
            .map { it.second }
            // Many records are copies of one another, spaced differently.
            .distinctBy { found -> found.text.lines().map { it.trim() }.filter { it.isNotEmpty() } }
    }

    private fun fits(
        record: Json,
        song: LyricsQuery,
    ): Boolean {
        val theirs = plain(record["artistName"].string.orEmpty())
        val ours = plain(song.artist)
        return plain(unfeatured(record["trackName"].string.orEmpty())) == plain(unfeatured(song.title)) &&
            theirs.isNotEmpty() && (ours in theirs || theirs in ours)
    }

    private fun apart(
        record: Json,
        song: LyricsQuery,
    ): Long = record["duration"].decimal?.let { abs((it * MS_PER_SECOND).toLong() - song.durationMs) } ?: Long.MAX_VALUE

    private fun lyricsOf(record: Json): LyricsAnswer.Found? {
        val words = record["lyricsfile"].string?.let(::wordTimedLrc)
        val lines = record["syncedLyrics"].string?.takeIf { it.isNotBlank() }
        val text = record["plainLyrics"].string?.takeIf { it.isNotBlank() }
        return when {
            words != null -> LyricsAnswer.Found(words, wordByWord = true)
            lines != null -> LyricsAnswer.Found(lines)
            text != null -> LyricsAnswer.Found(text)
            record["instrumental"].flag == true -> LyricsAnswer.Found(NOTHING_TO_SING)
            else -> null
        }
    }

    /** Lower is better. */
    private fun rank(found: LyricsAnswer.Found): Int =
        when {
            found.wordByWord -> 0
            found.text == NOTHING_TO_SING -> UNSUNG
            found.text.trimStart().startsWith('[') -> 1
            else -> 2
        }

    private companion object {
        const val SEARCH = "https://lrclib.net/api/search"
        const val MOST_APART_MS = 2_000L
        const val MS_PER_SECOND = 1_000
        const val UNSUNG = 3

        /** The mark the lyric reader takes to mean an instrumental. */
        const val NOTHING_TO_SING = "[au: instrumental]"
    }
}

private val featured = Regex("""\s*[(\[](feat|ft|featuring|with)\b[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)

/** A title without its "(feat. …)", which some list and some don't. */
internal fun unfeatured(title: String): String = title.replace(featured, "").trim().ifEmpty { title }
