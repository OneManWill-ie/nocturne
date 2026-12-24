package dev.nocturne.playback.lastfm

import dev.nocturne.library.tags.tagName

/**
 * Writes a field from a song's tags, after foobar2000's fashion: %artist% is that
 * tag's value, part in [square brackets] is left out unless a tag inside it has
 * one, and %genre=podcast% is the value only when it is that.
 */
fun formatTags(
    format: String,
    values: (name: String) -> List<String>,
): String {
    val open = mutableListOf(Part())
    for (token in tokens.findAll(format).map { it.value }) {
        val part = open.last()
        when {
            token == "[" -> open.add(Part())
            token == "]" && open.size > 1 -> {
                open.removeAt(open.lastIndex)
                if (part.filled) open.last().add(part.text, filled = true)
            }
            token.length > 2 && token.startsWith('%') -> {
                val value = valueOfField(token.substring(1, token.length - 1), values)
                part.add(value, filled = value.isNotEmpty())
            }
            else -> part.add(if (token == "%%") "%" else token, filled = false)
        }
    }
    // A bracket never closed was only a bracket.
    return open.map { it.text.toString() }.reduce { before, inside -> "$before[$inside" }.trim()
}

private fun valueOfField(
    field: String,
    values: (name: String) -> List<String>,
): String {
    val found = values(tagName(field.substringBefore('=')))
    val wanted = field.substringAfter('=', "").trim()
    val kept = if ('=' in field) found.filter { it.equals(wanted, ignoreCase = true) } else found
    return kept.joinToString(", ")
}

private class Part {
    val text = StringBuilder()
    var filled = false

    fun add(
        more: CharSequence,
        filled: Boolean,
    ) {
        text.append(more)
        this.filled = this.filled || filled
    }
}

// %%, a %tag%, a bracket, a run of anything else, or a % on its own.
private val tokens = Regex("""%%|%[^%\[\]\s][^%\[\]]*%|\[|]|[^%\[\]]+|%""")
