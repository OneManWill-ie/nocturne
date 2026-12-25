package dev.nocturne.library.online

/**
 * Just enough JSON to read what the music sites answer. Asking for something
 * that isn't there gives an empty value rather than failing.
 */
class Json private constructor(private val value: Any?) {
    operator fun get(key: String): Json = Json((value as? Map<*, *>)?.get(key))

    val list: List<Json> get() = (value as? List<*>).orEmpty().map(::Json)
    val exists: Boolean get() = value != null
    val string: String? get() = value as? String
    val number: Long? get() = (value as? Double)?.toLong()
    val decimal: Double? get() = value as? Double
    val flag: Boolean? get() = value as? Boolean
    val names: List<String> get() = (value as? Map<*, *>)?.keys?.filterIsInstance<String>().orEmpty()

    companion object {
        /** Text that isn't JSON reads as an empty value. */
        fun parse(text: String): Json = Json(runCatching { JsonReader(text).value() }.getOrNull())
    }
}

private class JsonReader(private val text: String) {
    private var at = 0

    fun value(): Any? =
        when (peek()) {
            '{' -> members()
            '[' -> items()
            '"' -> string()
            else -> word()
        }

    private fun peek(): Char {
        while (text[at].isWhitespace()) at++
        return text[at]
    }

    private fun members(): Map<String, Any?> {
        val found = LinkedHashMap<String, Any?>()
        sequence('}') {
            val name = string()
            require(peek() == ':')
            at++
            found[name] = value()
        }
        return found
    }

    private fun items(): List<Any?> {
        val found = ArrayList<Any?>()
        sequence(']') { found.add(value()) }
        return found
    }

    /** Steps through what sits between an opening bracket and [close], commas and all. */
    private fun sequence(
        close: Char,
        each: () -> Unit,
    ) {
        at++
        while (peek() != close) {
            each()
            if (peek() == ',') at++ else require(text[at] == close)
        }
        at++
    }

    private fun string(): String {
        require(peek() == '"')
        at++
        val built = StringBuilder()
        while (text[at] != '"') {
            if (text[at] == '\\') escaped(built) else built.append(text[at++])
        }
        at++
        return built.toString()
    }

    private fun escaped(into: StringBuilder) {
        val mark = text[at + 1]
        at += 2
        if (mark == 'u') {
            into.append(text.substring(at, at + UNICODE_DIGITS).toInt(HEX).toChar())
            at += UNICODE_DIGITS
        } else {
            val plain = ESCAPES.indexOf(mark)
            into.append(if (plain < 0) mark else MEANINGS[plain])
        }
    }

    /** A number, true, false or null. */
    private fun word(): Any? {
        val start = at
        while (at < text.length && text[at] !in ENDS && !text[at].isWhitespace()) at++
        return when (val word = text.substring(start, at)) {
            "true" -> true
            "false" -> false
            "null" -> null
            else -> word.toDouble()
        }
    }

    private companion object {
        const val UNICODE_DIGITS = 4
        const val HEX = 16
        const val ESCAPES = "nrtbf"
        const val MEANINGS = "\n\r\t\b\u000c"
        const val ENDS = ",]}"
    }
}
