package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether the kinds switched off in search stay off the next time it is opened. */
object SearchFilters {
    var remembered by mutableStateOf(false)
        private set

    fun load(context: Context) {
        remembered = preferences(context).getBoolean(REMEMBERED, false)
    }

    fun set(
        context: Context,
        value: Boolean,
    ) {
        preferences(context).edit().putBoolean(REMEMBERED, value).apply()
        remembered = value
    }

    /** The names of the kinds a search starts without: none, unless they are remembered. */
    fun startingWithout(context: Context): List<String> =
        if (remembered) {
            preferences(context).getString(LEFT_OUT, "").orEmpty().split(',').filter(String::isNotEmpty)
        } else {
            emptyList()
        }

    fun leaveOut(
        context: Context,
        names: List<String>,
    ) {
        preferences(context).edit().putString(LEFT_OUT, names.joinToString(",")).apply()
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val REMEMBERED = "search_remember_kinds"
    private const val LEFT_OUT = "search_left_out"
}
