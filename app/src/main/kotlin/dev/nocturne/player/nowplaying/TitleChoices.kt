package dev.nocturne.player.nowplaying

import android.content.Context
import android.content.SharedPreferences
import dev.nocturne.library.online.Translations
import dev.nocturne.playback.lastfm.formatTags

/** When the second title is worth showing. */
enum class TitleWhen(val label: String) {
    Always("Whenever there is one"),
    OtherAlphabets("Only for titles not in the Latin alphabet"),
}

/** One of the other titles a file can carry: whether it is read, and whether it leads. */
data class TitleSource(
    /** The tag it is in, or a format with several. */
    val format: String,
    val read: Boolean = true,
    /** Written large, in the song's title's place, rather than beside it in grey. */
    val main: Boolean = false,
)

/**
 * What Now Playing writes as the song's title and beside it, from formats with
 * %tags% in them, and when the one beside it appears.
 */
data class TitleChoices(
    val shown: Boolean = true,
    val title: String = TITLE,
    val translated: TitleSource = TitleSource(TRANSLATED),
    val original: TitleSource = TitleSource(ORIGINAL),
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
 *
 * A tag chosen to lead takes the title's place, the original ahead of the
 * translation when both are. Beside it go the other tags the file has, or else
 * the title it displaced.
 */
fun titled(
    usual: String,
    tags: Map<String, List<String>>,
    choices: TitleChoices,
): Titled {
    if (!choices.shown) return Titled(usual, null)
    val values = { name: String -> tags[name] ?: tags.alike(name) }
    val own = formatTags(choices.title, values).ifEmpty { usual }
    val found =
        listOf(choices.original, choices.translated)
            .filter { it.read }
            .map { it to formatTags(it.format, values) }
            .filter { (_, text) -> text.isNotEmpty() }
    val title = found.firstOrNull { (source, _) -> source.main }?.second ?: own
    val others =
        found.map { it.second }
            .filterNot { it.equals(title, ignoreCase = true) }
            .distinctBy(String::lowercase)
    val aside = others.joinToString(" / ").ifEmpty { own.takeUnless { it.equals(title, ignoreCase = true) }.orEmpty() }
    val wanted =
        aside.isNotEmpty() &&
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
    val others = listOf(choices.original, choices.translated).filter { it.read }.map { it.format }
    val formats = (others + choices.title).joinToString(" ").lowercase()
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

/**
 * What the one format for the title and one for beside it, as they used to be
 * saved, come to now.
 */
internal fun carriedOver(
    title: String?,
    aside: String?,
): TitleChoices {
    val usual = TitleChoices()
    val led =
        when (title) {
            null -> usual
            TitleChoices.TRANSLATED -> usual.copy(translated = usual.translated.copy(main = true))
            TitleChoices.ORIGINAL -> usual.copy(original = usual.original.copy(main = true))
            else -> usual.copy(title = title)
        }
    // A tag of the user's own choosing beside the title stays the only one there.
    val plain = aside == null || aside == TitleChoices.TRANSLATED || aside == TitleChoices.ORIGINAL
    return if (plain || aside == BOTH_AT_ONCE) {
        led
    } else {
        led.copy(
            translated = led.translated.copy(format = aside.orEmpty()),
            original = led.original.copy(read = false),
        )
    }
}

/** A preset there used to be, for having both. */
private const val BOTH_AT_ONCE = "%translatedtitle%[ / %originaltitle%]"

class TitleStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("titles", Context.MODE_PRIVATE))

    fun load(): TitleChoices {
        val usual = titles()
        val saved = preferences.getString(WHEN, null)
        return usual.copy(
            shown = preferences.getBoolean(SHOWN, usual.shown),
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
            .put(TRANSLATED, choices.translated)
            .put(ORIGINAL, choices.original)
            .putString(WHEN, choices.showWhen.name)
            .putString(ONLY_IF, choices.onlyIf)
            .putBoolean(LOOK_UP, choices.lookUp)
            .putBoolean(LOOK_UP_LATIN, choices.lookUpLatin)
            .putBoolean(ROMANISED, choices.romanised)
            .putBoolean(SAVE_TO_FILE, choices.saveToFile)
            .apply()
    }

    /** The choice of titles, from before there were two other ones if need be. */
    private fun titles(): TitleChoices {
        val title = preferences.getString(TITLE, null)
        if (!preferences.contains(TRANSLATED + FORMAT)) {
            return carriedOver(title, preferences.getString(ASIDE, null))
        }
        val usual = TitleChoices()
        return usual.copy(
            title = title ?: usual.title,
            translated = source(TRANSLATED, usual.translated),
            original = source(ORIGINAL, usual.original),
        )
    }

    private fun source(
        name: String,
        usual: TitleSource,
    ) = TitleSource(
        format = preferences.getString(name + FORMAT, null) ?: usual.format,
        read = preferences.getBoolean(name + READ, usual.read),
        main = preferences.getBoolean(name + MAIN, usual.main),
    )

    private fun SharedPreferences.Editor.put(
        name: String,
        source: TitleSource,
    ) = putString(name + FORMAT, source.format)
        .putBoolean(name + READ, source.read)
        .putBoolean(name + MAIN, source.main)

    private companion object {
        const val SHOWN = "shown"
        const val TITLE = "title"
        const val ASIDE = "aside"
        const val TRANSLATED = "translated"
        const val ORIGINAL = "original"
        const val FORMAT = "_format"
        const val READ = "_read"
        const val MAIN = "_main"
        const val WHEN = "when"
        const val ONLY_IF = "only_if"
        const val LOOK_UP = "look_up"
        const val LOOK_UP_LATIN = "look_up_latin"
        const val ROMANISED = "romanised"
        const val SAVE_TO_FILE = "save_to_file"
    }
}
