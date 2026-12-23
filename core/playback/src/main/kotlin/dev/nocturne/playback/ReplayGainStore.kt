package dev.nocturne.playback

import android.content.Context
import android.content.SharedPreferences
import dev.nocturne.dsp.ReplayGainMode
import dev.nocturne.dsp.ReplayGainSettings
import dev.nocturne.dsp.ReplayGainSource

/** The ReplayGain settings, shared by the settings dialog and the player. */
class ReplayGainStore(context: Context) {
    private val preferences = context.getSharedPreferences("replaygain", Context.MODE_PRIVATE)

    fun load(): ReplayGainSettings {
        val defaults = ReplayGainSettings()
        return ReplayGainSettings(
            mode = ReplayGainMode.entries.named(preferences.getString(MODE, null)) ?: defaults.mode,
            source = ReplayGainSource.entries.named(preferences.getString(SOURCE, null)) ?: defaults.source,
            preampDb = preferences.getFloat(PREAMP, defaults.preampDb),
            untaggedPreampDb = preferences.getFloat(UNTAGGED, defaults.untaggedPreampDb),
        )
    }

    fun save(settings: ReplayGainSettings) {
        preferences.edit()
            .putString(MODE, settings.mode.name)
            .putString(SOURCE, settings.source.name)
            .putFloat(PREAMP, settings.preampDb)
            .putFloat(UNTAGGED, settings.untaggedPreampDb)
            .apply()
    }

    /** Calls [onChange] after every save until the returned function is called. */
    fun watch(onChange: (ReplayGainSettings) -> Unit): () -> Unit {
        // Preferences hold listeners weakly; the returned closure keeps this one alive.
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange(load()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun <T : Enum<T>> List<T>.named(name: String?): T? = firstOrNull { it.name == name }

    private companion object {
        const val MODE = "mode"
        const val SOURCE = "source"
        const val PREAMP = "preamp_db"
        const val UNTAGGED = "untagged_preamp_db"
    }
}
