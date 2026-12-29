package dev.nocturne.library.lyrics

// The stamps a line starts with, and those before its words.
private val leading = Regex("""^(\s*)((?:\[\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?]\s*)+)""")
private val stamp = Regex("""([\[<])(\d{1,3}):(\d{1,2})(?:([.:])(\d{1,3}))?([]>])""")
private val wordStamp = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")

private const val MS_PER_MINUTE = 60_000L
private const val MS_PER_SECOND = 1_000L
private const val MILLI_DIGITS = 3
private const val MARK = 4
private const val FRACTION = 5
private const val CLOSE = 6

/**
 * [text] with every timestamp moved [byMs] later, or sooner when negative, none
 * going before the start of the song. Everything else is left as written, so
 * work from the original each time: what was held at the start stays there.
 */
fun shiftLyrics(
    text: String,
    byMs: Int,
): String {
    if (byMs == 0) return text
    return text.split('\n').joinToString("\n") { row -> shiftRow(row, byMs) }
}

private fun shiftRow(
    row: String,
    byMs: Int,
): String {
    val head = leading.find(row)?.value.orEmpty()
    val rest = row.substring(head.length)
    return stamp.replace(head) { moved(it, byMs) } +
        wordStamp.replace(rest) { word -> stamp.replace(word.value) { moved(it, byMs) } }
}

private fun moved(
    found: MatchResult,
    byMs: Int,
): String {
    val (open, minutes, seconds) = found.destructured
    val mark = found.groupValues[MARK]
    val fraction = found.groupValues[FRACTION]
    val close = found.groupValues[CLOSE]
    val at =
        minutes.toLong() * MS_PER_MINUTE + seconds.toLong() * MS_PER_SECOND +
            fraction.padEnd(MILLI_DIGITS, '0').toLong()
    val to = (at + byMs).coerceAtLeast(0)
    val millis = (to % MS_PER_SECOND).toString().padStart(MILLI_DIGITS, '0')
    // Hundredths, as LRC has them, unless the file counts in thousandths.
    val part = if (fraction.length == MILLI_DIGITS) millis else millis.take(2)
    val whole = (to / MS_PER_MINUTE).toString().padStart(minutes.length.coerceAtLeast(2), '0')
    val secondsLeft = (to % MS_PER_MINUTE / MS_PER_SECOND).toString().padStart(2, '0')
    return "$open$whole:$secondsLeft${mark.ifEmpty { "." }}$part$close"
}
