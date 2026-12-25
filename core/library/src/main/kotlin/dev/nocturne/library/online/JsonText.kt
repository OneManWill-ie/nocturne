package dev.nocturne.library.online

private const val INDENT = "  "
private const val PLAIN_FROM = 0x20
private const val HEX = 16
private const val UNICODE_DIGITS = 4

/** [value] written as JSON: maps, lists and sets of strings, numbers, booleans and nulls. */
fun jsonText(value: Any?): String = StringBuilder().also { write(value, "", it) }.toString()

private fun write(
    value: Any?,
    margin: String,
    into: StringBuilder,
) {
    val inner = margin + INDENT
    when (value) {
        is Map<*, *> ->
            block("{}", value.entries, margin, into) { (name, held) ->
                quoted(name.toString(), into)
                into.append(": ")
                write(held, inner, into)
            }
        is Collection<*> -> block("[]", value, margin, into) { write(it, inner, into) }
        is String -> quoted(value, into)
        else -> into.append(value)
    }
}

/** One item to a line between the two [brackets], a step further in than [margin]. */
private fun <T> block(
    brackets: String,
    items: Collection<T>,
    margin: String,
    into: StringBuilder,
    each: (T) -> Unit,
) {
    into.append(brackets.first())
    items.forEachIndexed { index, item ->
        if (index > 0) into.append(',')
        into.append('\n').append(margin).append(INDENT)
        each(item)
    }
    if (items.isNotEmpty()) into.append('\n').append(margin)
    into.append(brackets.last())
}

private fun quoted(
    text: String,
    into: StringBuilder,
) {
    into.append('"')
    for (letter in text) {
        when {
            letter == '"' || letter == '\\' -> into.append('\\').append(letter)
            letter.code < PLAIN_FROM ->
                into.append("\\u").append(letter.code.toString(HEX).padStart(UNICODE_DIGITS, '0'))
            else -> into.append(letter)
        }
    }
    into.append('"')
}
