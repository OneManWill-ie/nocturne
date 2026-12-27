package dev.nocturne.player.ui

import android.content.Context
import android.view.HapticFeedbackConstants

/** The buzz as the side grip reaches each new letter, month or year. */
enum class LetterBuzz(
    val label: String,
    /** What to ask the phone for; none when off. */
    val feedback: Int?,
) {
    Off("Off", null),
    Light("Light", HapticFeedbackConstants.CLOCK_TICK),
    Strong("Strong", HapticFeedbackConstants.VIRTUAL_KEY),
    ;

    companion object {
        const val KEY = "letter_buzz"

        fun of(name: String?): LetterBuzz = entries.firstOrNull { it.name == name } ?: Light

        fun saved(context: Context): LetterBuzz = of(store(context).getString(KEY, null))

        fun save(
            context: Context,
            buzz: LetterBuzz,
        ) {
            store(context).edit().putString(KEY, buzz.name).apply()
        }

        private fun store(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    }
}

/** Whether going from [previous] to [next] is reaching somewhere new. The first touch is not. */
fun reachesNewLetter(
    previous: String?,
    next: String?,
): Boolean = previous != null && next != null && previous != next
