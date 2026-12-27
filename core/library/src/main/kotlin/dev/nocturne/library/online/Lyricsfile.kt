package dev.nocturne.library.online

/*
 * LRCLIB's "Lyricsfile" is YAML: lines with a start time, each with words that
 * have their own. Only the word timing is wanted from it, so this reads just
 * that shape, and gives up on anything written any other way.
 */

private class TimedWord(val text: String, var startMs: Long? = null)

private class TimedLine(val text: String) {
    var startMs: Long? = null
    val words = mutableListOf<TimedWord>()
}

/** The file as enhanced LRC; null unless it has words with times of their own. */
fun wordTimedLrc(lyricsfile: String): String? =
    timedLines(lyricsfile)?.takeIf { lines -> lines.any { it.words.isNotEmpty() } }?.joinToString("\n") { line ->
        val words = line.words.joinToString("") { "<${stamp(it.startMs ?: 0L)}>${it.text}" }
        "[${stamp(line.startMs ?: 0L)}]" + words.ifEmpty { line.text }
    }

/** The entries under "lines:"; null if any of them can't be read. */
private fun timedLines(source: String): List<TimedLine>? {
    val rows = source.lines().dropWhile { it.trimEnd() != "lines:" }.drop(1)
    val lines = mutableListOf<TimedLine>()
    for (row in rows.takeWhile { it.isEmpty() || it.first() in " -" }) {
        if (row.isNotBlank() && !take(lines, row)) return null
    }
    return lines.takeIf { found -> found.all { it.startMs != null && it.words.all { word -> word.startMs != null } } }
}

/** Puts one row into [lines]; false if it isn't something expected. */
private fun take(
    lines: MutableList<TimedLine>,
    row: String,
): Boolean {
    val indent = row.indexOfFirst { it != ' ' }
    val item = row.startsWith("- ", indent)
    val entry = row.substring(if (item) indent + 2 else indent)
    val key = entry.substringBefore(':')
    val value = entry.substringAfter(':', "").trim()
    // A word sits two deeper than its line, and so does what belongs to the line.
    val ofWord = if (item) indent > 0 else indent > 2
    return when (key) {
        "text" -> item && addText(lines, value, ofWord)
        "start_ms" -> setStart(lines, value.toLongOrNull(), ofWord)
        else -> key == "end_ms" || key == "words"
    }
}

/** Starts a word of the last line, or a new line. */
private fun addText(
    lines: MutableList<TimedLine>,
    value: String,
    ofWord: Boolean,
): Boolean {
    val text = scalar(value) ?: return false
    return if (ofWord) lines.lastOrNull()?.words?.add(TimedWord(text)) == true else lines.add(TimedLine(text))
}

private fun setStart(
    lines: List<TimedLine>,
    ms: Long?,
    ofWord: Boolean,
): Boolean {
    val line = lines.lastOrNull()
    val word = line?.words?.lastOrNull()
    if (ofWord) word?.startMs = ms else line?.startMs = ms
    return if (ofWord) word != null else line != null
}

/** A value on one line: bare, in single quotes or in double quotes. */
private fun scalar(value: String): String? =
    when {
        value.startsWith('\'') ->
            value.takeIf { it.length > 1 && it.endsWith('\'') }?.drop(1)?.dropLast(1)?.replace("''", "'")
        // YAML's double-quoted escapes are JSON's, for what turns up in lyrics.
        value.startsWith('"') -> Json.parse(value).string
        value.startsWith('|') || value.startsWith('>') -> null
        else -> value
    }

private fun stamp(ms: Long): String {
    val minutes = ms / MS_PER_MINUTE
    val seconds = ms % MS_PER_MINUTE / MS_PER_SECOND
    return "%02d:%02d.%03d".format(java.util.Locale.ROOT, minutes, seconds, ms % MS_PER_SECOND)
}

private const val MS_PER_MINUTE = 60_000L
private const val MS_PER_SECOND = 1_000L
