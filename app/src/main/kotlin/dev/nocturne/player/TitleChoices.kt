package dev.nocturne.player

import android.content.Context
import android.content.SharedPreferences
import dev.nocturne.library.online.Translations
import dev.nocturne.playback.lastfm.formatTags

/** When the second title is worth showing. */
enum class TitleWhen(val label: String) {
    Always("Whenever there is one"),
    OtherAlphabets("Only for titles not in the Latin alphabet"),
}

/**
 * What Now Playing writes as the song's title and beside it, each a format with
 * %tags% in it, and when the one beside it appears.
 */
data class TitleChoices(
    val shown: Boolean = true,
    val title: String = TITLE,
    val aside: String = TRANSLATED,
    val showWhen: TitleWhen = TitleWhen.Always,
    /** If not empty, a format that has to come out as something, such as %language=jpn%. */
    val onlyIf: String = "",
    /** Whether MusicBrainz is asked about songs whose tags have no translation. */
    val lookUp: Boolean = false,
    /** Ask about titles in the Latin alphabet too, not only the others. */
    val lookUpLatin: Boolean = false,
    /** Stand a romanised spelling in where no translation is known. */
    val romanised: Boolean = false,
    /** Write a translation found online into the file as TRANSLATEDTITLE. */
    val saveToFile: Boolean = false,
) {
    companion object {
        const val TITLE = "%title%"
        const val TRANSLATED = "%translatedtitle%"
        const val ORIGINAL = "%originaltitle%"
    }
}

/** The title to write large, and the grey one beside it if there is to be one. */
data class Titled(val title: String, val aside: String?)

/**
 * [usual] is the title the library has, used whenever the chosen format comes to
 * nothing; [tags] are the file's, by the names [dev.nocturne.library.tags.tagName] gives.
 */
fun titled(
    usual: String,
    tags: Map<String, List<String>>,
    choices: TitleChoices,
): Titled {
    if (!choices.shown) return Titled(usual, null)
    val values = { name: String -> tags[name] ?: tags.alike(name) }
    val title = formatTags(choices.title, values).ifEmpty { usual }
    val aside = formatTags(choices.aside, values)
    val wanted =
        aside.isNotEmpty() && !aside.equals(title, ignoreCase = true) &&
            (choices.onlyIf.isBlank() || formatTags(choices.onlyIf, values).isNotEmpty()) &&
            (choices.showWhen == TitleWhen.Always || otherAlphabet(title) || otherAlphabet(usual))
    return Titled(title, aside.takeIf { wanted })
}

/** Whether the song is one to ask MusicBrainz about. */
fun wantsLookup(
    usual: String,
    tags: Map<String, List<String>>,
    choices: TitleChoices,
): Boolean {
    val formats = (choices.title + choices.aside).lowercase()
    return choices.shown && choices.lookUp &&
        ("%translatedtitle" in formats || "%romanizedtitle" in formats) &&
        tags.alike("TRANSLATEDTITLE").isEmpty() &&
        (choices.lookUpLatin || otherAlphabet(usual))
}

/** [tags] with what was found online filled in where the file says nothing. */
fun withFound(
    tags: Map<String, List<String>>,
    found: Translations?,
    romanised: Boolean,
): Map<String, List<String>> {
    if (found == null) return tags
    val all = tags.toMutableMap()
    val standIn = found.translated ?: found.romanized.takeIf { romanised }
    if (standIn != null && tags.alike("TRANSLATEDTITLE").isEmpty()) all["TRANSLATEDTITLE"] = listOf(standIn)
    val spelt = found.romanized
    if (spelt != null && tags.alike("ROMANIZEDTITLE").isEmpty()) all["ROMANIZEDTITLE"] = listOf(spelt)
    return all
}

/** Taggers differ over "Translated Title" and "TranslatedTitle"; they are one. */
private fun Map<String, List<String>>.alike(name: String): List<String> {
    val plain = name.replace("_", "")
    return entries.firstOrNull { it.key.replace("_", "") == plain }?.value.orEmpty()
}

private fun otherAlphabet(text: String): Boolean =
    text.codePoints().anyMatch {
        Character.isLetter(it) && Character.UnicodeScript.of(it) != Character.UnicodeScript.LATIN
    }

class TitleStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("titles", Context.MODE_PRIVATE))

    fun load(): TitleChoices {
        val usual = TitleChoices()
        val saved = preferences.getString(WHEN, null)
        return TitleChoices(
            shown = preferences.getBoolean(SHOWN, usual.shown),
            title = preferences.getString(TITLE, null) ?: usual.title,
            aside = preferences.getString(ASIDE, null) ?: usual.aside,
            showWhen = TitleWhen.entries.firstOrNull { it.name == saved } ?: usual.showWhen,
            onlyIf = preferences.getString(ONLY_IF, null) ?: usual.onlyIf,
            lookUp = preferences.getBoolean(LOOK_UP, usual.lookUp),
            lookUpLatin = preferences.getBoolean(LOOK_UP_LATIN, usual.lookUpLatin),
            romanised = preferences.getBoolean(ROMANISED, usual.romanised),
            saveToFile = preferences.getBoolean(SAVE_TO_FILE, usual.saveToFile),
        )
    }

    fun save(choices: TitleChoices) {
        preferences.edit()
            .putBoolean(SHOWN, choices.shown)
            .putString(TITLE, choices.title)
            .putString(ASIDE, choices.aside)
            .putString(WHEN, choices.showWhen.name)
            .putString(ONLY_IF, choices.onlyIf)
            .putBoolean(LOOK_UP, choices.lookUp)
            .putBoolean(LOOK_UP_LATIN, choices.lookUpLatin)
            .putBoolean(ROMANISED, choices.romanised)
            .putBoolean(SAVE_TO_FILE, choices.saveToFile)
            .apply()
    }

    private companion object {
        const val SHOWN = "shown"
        const val TITLE = "title"
        const val ASIDE = "aside"
        const val WHEN = "when"
        const val ONLY_IF = "only_if"
        const val LOOK_UP = "look_up"
        const val LOOK_UP_LATIN = "look_up_latin"
        const val ROMANISED = "romanised"
        const val SAVE_TO_FILE = "save_to_file"
    }
}
