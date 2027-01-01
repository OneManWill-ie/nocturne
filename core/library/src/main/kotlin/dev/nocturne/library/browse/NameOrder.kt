package dev.nocturne.library.browse

/** How names are filed when they are sorted and lettered. The app sets it from its settings. */
object NameOrder {
    /** The leading words that can be passed over. */
    val words = listOf("The", "A", "An")

    /** Those being passed over: with "The", "The Signals" sorts, and is lettered, under S. */
    @Volatile
    var skipped: Set<String> = emptySet()

    /** [name] as it is filed. A name that is nothing but the word keeps it. */
    fun filed(name: String): String {
        val trimmed = name.trimStart()
        val word = skipped.firstOrNull { trimmed.startsWith("$it ", ignoreCase = true) } ?: return name
        return trimmed.substring(word.length).trimStart().ifEmpty { name }
    }

    /** What two names are compared by, capitals aside. */
    fun key(name: String): String = filed(name).lowercase()
}
