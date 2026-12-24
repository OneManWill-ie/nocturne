package dev.nocturne.playback.sleep

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What was last asked for, offered again next time. */
data class SleepChoices(
    val minutes: Int = 30,
    val finishSong: Boolean = false,
    val fadeSeconds: Int = 10,
)

/**
 * The one sleep timer. The screens set it; the playback service, in the same
 * process, carries it out.
 */
object SleepTimer {
    private val current = MutableStateFlow<Sleep?>(null)
    val running: StateFlow<Sleep?> = current.asStateFlow()

    fun start(choices: SleepChoices) {
        val deadline = SystemClock.elapsedRealtime() + choices.minutes * MINUTE_MS
        current.value = Sleep(deadline, choices.finishSong, choices.fadeSeconds * SECOND_MS)
    }

    fun atEndOfSong() {
        current.value = Sleep(deadline = null)
    }

    fun cancel() {
        current.value = null
    }

    private const val SECOND_MS = 1_000L
    private const val MINUTE_MS = 60_000L
}

class SleepStore(context: Context) {
    private val preferences = context.getSharedPreferences("sleep", Context.MODE_PRIVATE)

    fun load(): SleepChoices {
        val usual = SleepChoices()
        return SleepChoices(
            minutes = preferences.getInt(MINUTES, usual.minutes),
            finishSong = preferences.getBoolean(FINISH, usual.finishSong),
            fadeSeconds = preferences.getInt(FADE, usual.fadeSeconds),
        )
    }

    fun save(choices: SleepChoices) {
        preferences.edit()
            .putInt(MINUTES, choices.minutes)
            .putBoolean(FINISH, choices.finishSong)
            .putInt(FADE, choices.fadeSeconds)
            .apply()
    }

    private companion object {
        const val MINUTES = "minutes"
        const val FINISH = "finish_song"
        const val FADE = "fade_seconds"
    }
}
