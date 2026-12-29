package dev.nocturne.library.lyrics

/** The words looked for behind the stars unless others are chosen, likeliest first. */
val USUAL_SWEARS: List<String> =
    listOf(
        "fuck", "shit", "bitch", "ass", "hell", "dick", "damn", "cunt", "cock", "pussy", "piss",
        "asshole", "bastard", "goddamn", "motherfuck", "bullshit", "shitty", "shitting", "whore",
        "slut", "prick", "twat", "wank", "arse", "arsehole", "bollocks", "dickhead",
    )

/** One censored spelling, what it was taken to be, and how often it came up. */
data class Restored(val written: String, val word: String, val times: Int)

data class Uncensored(
    val text: String,
    val restored: List<Restored>,
    /** Starred spellings that fit none of the words, left as they were. */
    val unknown: List<String>,
)

private val censored = Regex("""[\p{L}*#']*[*#][\p{L}*#']*""")
private val endings = listOf("", "s", "es", "ed", "er", "ers", "ing", "in")
private const val SHORTEST = 3

/**
 * Puts back the letters that "f***" and the like hide, going by the letters
 * still showing and the length. A spelling has to start with a letter, so that
 * *sighs* is left alone. [words] are tried in order, as whole words first and
 * then with the usual endings.
 */
fun uncensor(
    text: String,
    words: List<String> = USUAL_SWEARS,
): Uncensored {
    val list = words.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    val counts = LinkedHashMap<Pair<String, String>, Int>()
    val unknown = LinkedHashSet<String>()
    val restored =
        censored.replace(text) { found ->
            val token = found.value.trim('\'')
            val word = if (token.length >= SHORTEST && token.first().isLetter()) behind(token, list) else null
            if (word == null) {
                if (isHidden(token)) unknown.add(token)
                found.value
            } else {
                val cased = cased(token, word)
                counts.merge(token to cased, 1, Int::plus)
                found.value.replace(token, cased)
            }
        }
    val changes = counts.map { (pair, times) -> Restored(pair.first, pair.second, times) }
    return Uncensored(restored, changes, unknown.toList())
}

/** Worth telling of: enough stars to be a word, not the pair round an aside. */
private fun isHidden(token: String): Boolean {
    val stars = token.count { it == '*' || it == '#' }
    return token.length >= SHORTEST && stars >= 2 && !(token.startsWith('*') && token.endsWith('*') && stars == 2)
}

private fun behind(
    token: String,
    words: List<String>,
): String? {
    for (ending in endings) {
        for (word in words) {
            if (fits(token, word, ending)) return word + ending
        }
    }
    return null
}

private fun fits(
    token: String,
    word: String,
    ending: String,
): Boolean {
    val full = word + ending
    val showing =
        full.length == token.length &&
            token.indices.all { token[it] == '*' || token[it] == '#' || token[it].lowercaseChar() == full[it] }
    // The stars have to hide some of the word itself, not only its ending.
    return showing && token.take(word.length).any { it == '*' || it == '#' }
}

/** [word] in the capitals of [token]: all of them, the first, or none. */
private fun cased(
    token: String,
    word: String,
): String {
    val letters = token.filter { it.isLetter() }
    val shouted = letters.length > 1 && letters.all { it.isUpperCase() }
    val kept = word.mapIndexed { at, letter -> if (token[at].isUpperCase()) letter.uppercaseChar() else letter }
    return if (shouted) word.uppercase() else kept.joinToString("")
}
