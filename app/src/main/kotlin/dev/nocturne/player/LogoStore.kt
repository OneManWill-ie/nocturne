package dev.nocturne.player

import android.content.Context
import android.content.SharedPreferences

/** Whether band logos are shown, and where else they may come from. */
data class LogoChoices(
    val show: Boolean = true,
    /** Name artists by their logo in the lists of them too, not only on their page and menu. */
    val inList: Boolean = false,
    /** A black logo is drawn white, so it can be seen on the dark background. */
    val lighten: Boolean = true,
    /** On an artist page with no cover picture, a light or dark wash behind the logo to set it off. */
    val shade: Boolean = true,
    val fetch: Boolean = false,
    /** Keep a copy of a fetched logo among the music. */
    val save: Boolean = false,
    /** The user's own TheAudioDB key, if they have one; without it only Wikimedia is asked. */
    val audioDbKey: String = "",
)

class LogoStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("logos", Context.MODE_PRIVATE))

    fun load(): LogoChoices {
        val usual = LogoChoices()
        return LogoChoices(
            show = preferences.getBoolean(SHOW, usual.show),
            inList = preferences.getBoolean(IN_LIST, usual.inList),
            lighten = preferences.getBoolean(LIGHTEN, usual.lighten),
            shade = preferences.getBoolean(SHADE, usual.shade),
            fetch = preferences.getBoolean(FETCH, usual.fetch),
            save = preferences.getBoolean(SAVE, usual.save),
            audioDbKey = preferences.getString(KEY, null) ?: usual.audioDbKey,
        )
    }

    fun save(choices: LogoChoices) {
        preferences.edit()
            .putBoolean(SHOW, choices.show)
            .putBoolean(IN_LIST, choices.inList)
            .putBoolean(LIGHTEN, choices.lighten)
            .putBoolean(SHADE, choices.shade)
            .putBoolean(FETCH, choices.fetch)
            .putBoolean(SAVE, choices.save)
            .putString(KEY, choices.audioDbKey.trim())
            .apply()
    }

    private companion object {
        const val SHOW = "show"
        const val IN_LIST = "in_list"
        const val LIGHTEN = "lighten"
        const val SHADE = "shade"
        const val FETCH = "fetch"
        const val SAVE = "save"
        const val KEY = "audiodb_key"
    }
}
