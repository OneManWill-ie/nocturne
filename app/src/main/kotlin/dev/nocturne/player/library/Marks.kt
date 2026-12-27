package dev.nocturne.player.library

import android.content.Context
import android.content.SharedPreferences
import dev.nocturne.library.tags.tagName

/** A letter shown after a song's title. */
enum class Mark(val letter: String, val label: String) {
    Explicit("E", "Explicit"),
    Clean("C", "Clean version"),
    Instrumental("I", "Instrumental"),
}

/** A tag, and what it has to say. [names] may list several, with commas between. */
data class TagRule(val names: String, val value: String) {
    fun matches(tags: Map<String, List<String>>): Boolean {
        val wanted = names.split(',', ';').map { plain(it.trim().trim('%')) }.filter(String::isNotEmpty)
        val said = value.trim()
        if (said.isEmpty()) return false
        return tags.any { (name, values) ->
            plain(name) in wanted && values.any { it.trim().equals(said, ignoreCase = true) }
        }
    }

    // "iTunes Advisory", "ITUNES_ADVISORY" and "itunesadvisory" are one tag.
    private fun plain(name: String) = tagName(name).replace("_", "")
}

data class MarkChoices(
    val explicit: Boolean = false,
    val explicitRule: TagRule = TagRule(ADVISORY_TAGS, "1"),
    val clean: Boolean = false,
    val cleanRule: TagRule = TagRule(ADVISORY_TAGS, "2"),
    val instrumental: Boolean = false,
    /** The three ways of telling an instrumental; any that is on will do. */
    val byLyrics: Boolean = true,
    val byTag: Boolean = true,
    val instrumentalRule: TagRule = TagRule("INSTRUMENTAL", "1"),
    val byTitle: Boolean = false,
) {
    val any: Boolean get() = explicit || clean || instrumental
    val readsTags: Boolean get() = explicit || clean || (instrumental && byTag)
    val readsLyrics: Boolean get() = instrumental && byLyrics

    companion object {
        /** EXPLICIT as some taggers write it, and iTunes's own name for the same. */
        const val ADVISORY_TAGS = "EXPLICIT, ITUNESADVISORY"
    }
}

/** [sungNothing] is that the song's lyrics say it is instrumental. */
fun marksOf(
    title: String,
    tags: Map<String, List<String>>,
    sungNothing: Boolean,
    choices: MarkChoices,
): List<Mark> {
    val instrumental =
        (choices.byLyrics && sungNothing) ||
            (choices.byTag && choices.instrumentalRule.matches(tags)) ||
            (choices.byTitle && TITLED_INSTRUMENTAL.containsMatchIn(title))
    return listOfNotNull(
        Mark.Explicit.takeIf { choices.explicit && choices.explicitRule.matches(tags) },
        Mark.Clean.takeIf { choices.clean && choices.cleanRule.matches(tags) },
        Mark.Instrumental.takeIf { choices.instrumental && instrumental },
    )
}

// "(Instrumental)", "[Instrumental Mix]" or "- Instrumental"; not a song that merely uses the word.
private val TITLED_INSTRUMENTAL =
    Regex("""[(\[][^)\]]*\binstrumental\b[^)\]]*[)\]]|\s[-–]\s*instrumental\b""", RegexOption.IGNORE_CASE)

class MarkStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("marks", Context.MODE_PRIVATE))

    fun load(): MarkChoices {
        val usual = MarkChoices()
        return MarkChoices(
            explicit = preferences.getBoolean(EXPLICIT, usual.explicit),
            explicitRule = rule(EXPLICIT, usual.explicitRule),
            clean = preferences.getBoolean(CLEAN, usual.clean),
            cleanRule = rule(CLEAN, usual.cleanRule),
            instrumental = preferences.getBoolean(INSTRUMENTAL, usual.instrumental),
            byLyrics = preferences.getBoolean(BY_LYRICS, usual.byLyrics),
            byTag = preferences.getBoolean(BY_TAG, usual.byTag),
            instrumentalRule = rule(INSTRUMENTAL, usual.instrumentalRule),
            byTitle = preferences.getBoolean(BY_TITLE, usual.byTitle),
        )
    }

    fun save(choices: MarkChoices) {
        val editor =
            preferences.edit()
                .putBoolean(EXPLICIT, choices.explicit)
                .putBoolean(CLEAN, choices.clean)
                .putBoolean(INSTRUMENTAL, choices.instrumental)
                .putBoolean(BY_LYRICS, choices.byLyrics)
                .putBoolean(BY_TAG, choices.byTag)
                .putBoolean(BY_TITLE, choices.byTitle)
        val rules =
            listOf(
                EXPLICIT to choices.explicitRule,
                CLEAN to choices.cleanRule,
                INSTRUMENTAL to choices.instrumentalRule,
            )
        for ((mark, rule) in rules) editor.putString(mark + NAMES, rule.names).putString(mark + VALUE, rule.value)
        editor.apply()
    }

    /** Calls [onChange] after every save until the returned function is run. */
    fun watch(onChange: (MarkChoices) -> Unit): () -> Unit {
        // Preferences holds its listeners weakly; the returned closure keeps this one alive.
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange(load()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun rule(
        mark: String,
        usual: TagRule,
    ) = TagRule(
        preferences.getString(mark + NAMES, null) ?: usual.names,
        preferences.getString(mark + VALUE, null) ?: usual.value,
    )

    private companion object {
        const val EXPLICIT = "explicit"
        const val CLEAN = "clean"
        const val INSTRUMENTAL = "instrumental"
        const val BY_LYRICS = "by_lyrics"
        const val BY_TAG = "by_tag"
        const val BY_TITLE = "by_title"
        const val NAMES = "_tags"
        const val VALUE = "_value"
    }
}
