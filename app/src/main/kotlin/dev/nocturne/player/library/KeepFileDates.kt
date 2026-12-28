package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.tags.FileDates

/** Whether saving into a song's file leaves it with the date it had. */
object KeepFileDates {
    var on by mutableStateOf(false)
        private set

    fun load(context: Context) = apply(preferences(context).getBoolean(KEY, false))

    fun set(
        context: Context,
        value: Boolean,
    ) {
        preferences(context).edit().putBoolean(KEY, value).apply()
        apply(value)
    }

    private fun apply(value: Boolean) {
        on = value
        FileDates.keepOld = value
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val KEY = "keep_file_dates"
}
