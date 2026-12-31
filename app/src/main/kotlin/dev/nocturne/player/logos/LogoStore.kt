package dev.nocturne.player.logos

import android.content.Context
import android.content.SharedPreferences
import dev.nocturne.library.online.MORE_LOGOS

/** Whether band logos are shown, and where else they may come from. */
data class LogoChoices(
    val show: Boolean = true,
    /** Name artists by their logo in the lists of them too, not only on their page and menu. */
    val inList: Boolean = false,
    /** A black logo is drawn white, so it can be seen on the dark background. */
    val lighten: Boolean = true,
    /** On an artist page with no cover picture, what goes behind the logo to set it off. */
    val backing: LogoBacking = LogoBacking.Dark,
    /** On that page, a logo narrow enough goes up level with the back arrow. */
    val raise: Boolean = true,
    val fetch: Boolean = false,
    /** Keep a copy of a fetched logo among the music. */
    val save: Boolean = false,
    /** The user's own TheAudioDB key, if they have one; without it only Wikimedia is asked. */
    val audioDbKey: String = "",
    /** An artist may have several, of which one shows. */
    val several: Boolean = false,
    /** What the ones after the first are called among the music, {n} counting from 2. */
    val more: String = MORE_LOGOS,
    /** Show another of them each time an artist's page is left. */
    val random: Boolean = false,
    /** Swiping the logo on an artist's page goes to another. */
    val swipe: Boolean = false,
    /** The user's own fanart.tv key; without it that site isn't asked. */
    val fanartKey: String = "",
    /** Sites a search leaves out. */
    val skipped: Set<String> = emptySet(),
)

class LogoStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("logos", Context.MODE_PRIVATE))

    fun load(): LogoChoices {
        val usual = LogoChoices()
        return LogoChoices(
            show = preferences.getBoolean(SHOW, usual.show),
            inList = preferences.getBoolean(IN_LIST, usual.inList),
            lighten = preferences.getBoolean(LIGHTEN, usual.lighten),
            backing = backing(usual),
            raise = preferences.getBoolean(RAISE, usual.raise),
            fetch = preferences.getBoolean(FETCH, usual.fetch),
            save = preferences.getBoolean(SAVE, usual.save),
            audioDbKey = preferences.getString(KEY, null) ?: usual.audioDbKey,
            several = preferences.getBoolean(SEVERAL, usual.several),
            more = preferences.getString(MORE, null) ?: usual.more,
            random = preferences.getBoolean(RANDOM, usual.random),
            swipe = preferences.getBoolean(SWIPE, usual.swipe),
            fanartKey = preferences.getString(FANART_KEY, null) ?: usual.fanartKey,
            skipped = preferences.getStringSet(SKIPPED, null)?.toSet() ?: usual.skipped,
        )
    }

    private fun backing(usual: LogoChoices): LogoBacking {
        // Before there were kinds, it was only on or off.
        if (!preferences.getBoolean(SHADE, true)) return LogoBacking.None
        val kept = preferences.getString(BACKING, null)
        return LogoBacking.entries.firstOrNull { it.name == kept } ?: usual.backing
    }

    fun save(choices: LogoChoices) {
        preferences.edit()
            .putBoolean(SHOW, choices.show)
            .putBoolean(IN_LIST, choices.inList)
            .putBoolean(LIGHTEN, choices.lighten)
            .putString(BACKING, choices.backing.name)
            .remove(SHADE)
            .putBoolean(RAISE, choices.raise)
            .putBoolean(FETCH, choices.fetch)
            .putBoolean(SAVE, choices.save)
            .putString(KEY, choices.audioDbKey.trim())
            .putBoolean(SEVERAL, choices.several)
            .putString(MORE, choices.more)
            .putBoolean(RANDOM, choices.random)
            .putBoolean(SWIPE, choices.swipe)
            .putString(FANART_KEY, choices.fanartKey.trim())
            .putStringSet(SKIPPED, choices.skipped)
            .apply()
    }

    private companion object {
        const val SHOW = "show"
        const val IN_LIST = "in_list"
        const val LIGHTEN = "lighten"
        const val SHADE = "shade"
        const val BACKING = "backing"
        const val RAISE = "raise"
        const val FETCH = "fetch"
        const val SAVE = "save"
        const val KEY = "audiodb_key"
        const val SEVERAL = "several"
        const val MORE = "more_names"
        const val RANDOM = "random"
        const val SWIPE = "swipe"
        const val FANART_KEY = "fanart_key"
        const val SKIPPED = "skipped_sources"
    }
}
