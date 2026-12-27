package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether an album's discs go by the names in their tags rather than by number. */
object DiscTitles {
    var shown by mutableStateOf(true)
        private set

    fun load(context: Context) {
        shown = preferences(context).getBoolean(KEY, true)
    }

    fun set(
        context: Context,
        value: Boolean,
    ) {
        preferences(context).edit().putBoolean(KEY, value).apply()
        shown = value
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val KEY = "disc_names"
}
