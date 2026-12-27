package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether folders open one level at a time, or are all listed at once. */
object BrowseFolders {
    var levels by mutableStateOf(true)
        private set

    fun load(context: Context) {
        levels = preferences(context).getBoolean(KEY, true)
    }

    fun set(
        context: Context,
        value: Boolean,
    ) {
        preferences(context).edit().putBoolean(KEY, value).apply()
        levels = value
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val KEY = "folder_levels"
}
