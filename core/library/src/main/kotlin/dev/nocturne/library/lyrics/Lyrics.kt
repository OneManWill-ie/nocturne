package dev.nocturne.library.lyrics

/** How closely lyrics are tied to the music, least first. */
enum class LyricSync { None, Lines, Words }

/** A stretch of a line with its own start time; [text] keeps its trailing space. */
data class LyricWord(val timeMs: Long, val text: String)

data class LyricLine(
    val timeMs: Long?,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    /** When the line has been sung out, where the file says: a stamp after its last word. */
    val endMs: Long? = null,
)

data class Lyrics(
    val lines: List<LyricLine>,
    val sync: LyricSync,
    /** The lyrics only say there are none to sing, so there are no lines. */
    val instrumental: Boolean = false,
) {
    /** The line being sung at [positionMs], or -1 before the first. */
    fun lineAt(positionMs: Long): Int = lines.indexOfLast { it.timeMs != null && it.timeMs <= positionMs }

    /**
     * Whether line [at] has been sung out with a pause to follow: long enough
     * one that going dim and lit again isn't just a flicker.
     */
    internal fun sungOut(
        at: Int,
        positionMs: Long,
        lineDelayMs: Int,
        wordDelayMs: Int,
    ): Boolean {
        val end = lines.getOrNull(at)?.endMs?.plus(wordDelayMs) ?: return false
        val next = lines.getOrNull(at + 1)?.timeMs?.plus(lineDelayMs)
        return positionMs >= end && (next == null || next - end >= SHORTEST_PAUSE_MS)
    }
}

private const val SHORTEST_PAUSE_MS = 1_000L

/** How many of the line's words have started by [positionMs]. */
fun LyricLine.wordsSungAt(positionMs: Long): Int = words.count { it.timeMs <= positionMs }

/**
 * Where the display has got to: the line, how many of its words are lit, and
 * whether it is [over], with the next one yet to start.
 */
data class LyricMoment(val line: Int, val words: Int, val over: Boolean = false)

/** Positive delays show things later than the lyrics say, negative ones sooner. */
fun Lyrics.momentAt(
    positionMs: Long,
    lineDelayMs: Int,
    wordDelayMs: Int,
): LyricMoment {
    val line = lineAt(positionMs - lineDelayMs)
    val words = lines.getOrNull(line)?.wordsSungAt(positionMs - wordDelayMs) ?: 0
    return LyricMoment(line, words, sungOut(line, positionMs, lineDelayMs, wordDelayMs))
}

/**
 * Where to play from when a line is tapped, or one [word] of it: the point at
 * which the display, with these delays, reaches it.
 */
fun LyricLine.seekTarget(
    word: LyricWord?,
    lineDelayMs: Int,
    wordDelayMs: Int,
): Long {
    val target = if (word != null) word.timeMs + wordDelayMs else (timeMs ?: 0L) + lineDelayMs
    return target.coerceAtLeast(0L)
}

private val lineTag = Regex("""^\s*\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
private val wordTag = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")
private val infoTag = Regex("""^\s*\[([A-Za-z#]+):(.*)]\s*$""")
private val spaces = Regex("""\s+""")

private const val MS_PER_MINUTE = 60_000L
private const val MS_PER_SECOND = 1_000L
private const val FRACTION_DIGITS = 3

private fun millis(tag: MatchResult): Long {
    val (minutes, seconds, fraction) = tag.destructured
    // ".5" is half a second and ".05" a twentieth.
    val part = fraction.padEnd(FRACTION_DIGITS, '0').toLong()
    return minutes.toLong() * MS_PER_MINUTE + seconds.toLong() * MS_PER_SECOND + part
}

private val anyLineTag = Regex("""\[\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?]""")
private const val INSTRUMENTAL = "instrumental"

/**
 * Whether all that is written is "instrumental", however it is dressed up, or
 * the `[au: instrumental]` mark with nothing sung. The word among real lyrics
 * does not count.
 */
private fun saysInstrumental(rows: List<String>): Boolean {
    var marked = false
    val said = mutableListOf<String>()
    for (row in rows) {
        val tag = infoTag.find(row)
        if (tag == null) {
            said += row.replace(anyLineTag, "").replace(wordTag, "").filter(Char::isLetter).lowercase()
        } else if (tag.groupValues[1].equals("au", ignoreCase = true)) {
            marked = marked || tag.groupValues[2].trim().equals(INSTRUMENTAL, ignoreCase = true)
        }
    }
    val words = said.filter { it.isNotEmpty() }
    return words.all { it == INSTRUMENTAL } && (marked || words.isNotEmpty())
}

/**
 * Reads LRC, enhanced LRC (a `<time>` before each word) or plain text, from a
 * file or a tag. Returns null when there are no words in it at all.
 */
fun parseLyrics(source: String): Lyrics? {
    val rows = source.removePrefix("\uFEFF").lines()
    return if (saysInstrumental(rows)) Lyrics(emptyList(), LyricSync.None, instrumental = true) else sung(rows)
}

/** The words themselves, timed if the rows are stamped. */
private fun sung(rows: List<String>): Lyrics? {
    // [offset:] is in milliseconds; positive shows the lyrics sooner.
    val offset =
        rows.firstNotNullOfOrNull { row ->
            infoTag.find(row)?.takeIf { it.groupValues[1].equals("offset", ignoreCase = true) }
                ?.groupValues?.get(2)?.trim()?.toLongOrNull()
        } ?: 0L
    val timed = rows.flatMap { timedLines(it, offset) }.sortedBy { it.timeMs }
    if (timed.any { it.text.isNotEmpty() }) {
        val sync = if (timed.any { it.words.isNotEmpty() }) LyricSync.Words else LyricSync.Lines
        return Lyrics(timed, sync)
    }
    val plain =
        rows.filterNot { infoTag.matches(it) }
            .map { LyricLine(null, it.trim()) }
            .dropWhile { it.text.isEmpty() }
            .dropLastWhile { it.text.isEmpty() }
    return if (plain.isEmpty()) null else Lyrics(plain, LyricSync.None)
}

/** One row of the file: a line for each time it is stamped with, none if it isn't. */
private fun timedLines(
    row: String,
    offset: Long,
): List<LyricLine> {
    var rest = row
    val starts = mutableListOf<Long>()
    while (true) {
        val tag = lineTag.find(rest) ?: break
        starts.add(millis(tag))
        rest = rest.substring(tag.range.last + 1)
    }
    val words = words(rest, starts.firstOrNull(), offset)
    val end = ending(rest, offset)
    val text = if (words.isEmpty()) rest.replace(wordTag, "").trim() else words.joinToString("") { it.text }.trim()
    // A row stamped only word by word starts with its first word.
    if (starts.isEmpty()) return listOfNotNull(words.firstOrNull()?.let { LyricLine(it.timeMs, text, words, end) })
    return starts.map { start ->
        // A repeated line's word times belong to its first showing; later ones are shifted to match.
        val shift = start - starts.first()
        val sung = words.map { it.copy(timeMs = it.timeMs + shift) }
        LyricLine((start - offset).coerceAtLeast(0), text, sung, end?.plus(shift))
    }
}

/** The time of a stamp with words before it and nothing after: where the line ends. */
private fun ending(
    row: String,
    offset: Long,
): Long? {
    val last = wordTag.findAll(row).lastOrNull() ?: return null
    val closes =
        row.substring(last.range.last + 1).isBlank() &&
            row.substring(0, last.range.first).replace(wordTag, "").isNotBlank()
    return if (closes) (millis(last) - offset).coerceAtLeast(0) else null
}

private fun words(
    row: String,
    lineStart: Long?,
    offset: Long,
): List<LyricWord> {
    val tags = wordTag.findAll(row).toList()
    if (tags.isEmpty()) return emptyList()
    val pieces = mutableListOf<Pair<Long, String>>()
    // Anything before the first stamp is sung as the line starts.
    val lead = row.substring(0, tags.first().range.first)
    if (lead.isNotBlank()) pieces.add((lineStart ?: millis(tags.first())) to lead.trimStart())
    for ((at, tag) in tags.withIndex()) {
        val end = tags.getOrNull(at + 1)?.range?.first ?: row.length
        pieces.add(millis(tag) to row.substring(tag.range.last + 1, end))
    }
    val words = mutableListOf<LyricWord>()
    for ((time, piece) in pieces) {
        var text = piece.replace(spaces, " ")
        if (words.lastOrNull()?.text?.endsWith(' ') != false) text = text.trimStart()
        // A stamp with nothing after it only marks where the line ends.
        if (text.isNotEmpty()) words.add(LyricWord((time - offset).coerceAtLeast(0), text))
    }
    return words
}
