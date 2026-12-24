package dev.nocturne.playback.history

import android.content.Context
import android.content.SharedPreferences
import dev.nocturne.library.browse.PlayListChoice

private const val ALWAYS_ENOUGH_MS = 240_000L
private const val PERCENT = 100

/** How much of a song has to be heard before it counts as played. */
data class PlayHistoryChoices(
    val percent: Int = 50,
    val lists: PlayListChoice = PlayListChoice(),
)

/** Whether [playedMs] of a song is a play: [percent] of it, or four minutes. */
fun countsAsPlay(
    durationMs: Long,
    playedMs: Long,
    percent: Int,
): Boolean = durationMs > 0 && playedMs >= minOf(durationMs * percent / PERCENT, ALWAYS_ENOUGH_MS)

class PlayHistoryStore(context: Context) {
    private val preferences = context.getSharedPreferences("history", Context.MODE_PRIVATE)

    fun load(): PlayHistoryChoices {
        val usual = PlayHistoryChoices()
        return PlayHistoryChoices(
            percent = preferences.getInt(PERCENT_KEY, usual.percent),
            lists =
                PlayListChoice(
                    recent = preferences.getBoolean(RECENT, usual.lists.recent),
                    most = preferences.getBoolean(MOST, usual.lists.most),
                    length = preferences.getInt(LENGTH, usual.lists.length),
                ),
        )
    }

    fun save(choices: PlayHistoryChoices) {
        preferences.edit()
            .putInt(PERCENT_KEY, choices.percent)
            .putBoolean(RECENT, choices.lists.recent)
            .putBoolean(MOST, choices.lists.most)
            .putInt(LENGTH, choices.lists.length)
            .apply()
    }

    /** [onChange] runs after every save until the returned function is called. */
    fun watch(onChange: (PlayHistoryChoices) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange(load()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private companion object {
        const val PERCENT_KEY = "percent"
        const val RECENT = "recent"
        const val MOST = "most"
        const val LENGTH = "length"
    }
}
