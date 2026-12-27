package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.NameOrder

/** The leading words passed over when sorting by name, kept where screens can watch them. */
object SortWords {
    var ignored by mutableStateOf(emptySet<String>())
        private set

    fun load(context: Context) = use(preferences(context).getStringSet(KEY, null).orEmpty().toSet())

    fun set(
        context: Context,
        word: String,
        ignore: Boolean,
    ) {
        val next = if (ignore) ignored + word else ignored - word
        preferences(context).edit().putStringSet(KEY, next).apply()
        use(next)
    }

    private fun use(words: Set<String>) {
        NameOrder.skipped = words
        ignored = words
    }

    private fun preferences(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private const val KEY = "sort_skip_words"
}
