package dev.nocturne.library.browse

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** The separators the user has chosen, beyond ';' which always splits. */
class ArtistSeparators(context: Context) {
    private val preferences = context.getSharedPreferences("artists", Context.MODE_PRIVATE)

    fun load(): Set<String> = preferences.getStringSet(KEY, null).orEmpty().toSet()

    fun save(separators: Set<String>) {
        preferences.edit().putStringSet(KEY, separators).apply()
    }

    /** Puts the chosen mark between artists into use, and says what it is. */
    fun applyMark(): String {
        preferences.getString(MARK, null)?.let { artistMark = it }
        return artistMark
    }

    fun saveMark(mark: String) {
        preferences.edit().putString(MARK, mark).apply()
        artistMark = mark
    }

    /** What is chosen now, and again after every change. */
    fun changes(): Flow<Set<String>> =
        callbackFlow {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(load()) }
            preferences.registerOnSharedPreferenceChangeListener(listener)
            trySend(load())
            awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
        }

    private companion object {
        const val KEY = "separators"
        const val MARK = "mark"
    }
}
