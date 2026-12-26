package dev.nocturne.playback

import android.content.Context

/** How long play and pause take to fade. */
@Suppress("MagicNumber") // the lengths themselves
enum class PlayFade(val ms: Long) {
    Off(0),
    Quick(150),
    Gentle(400),
}

/** How playing, skipping and seeking behave (spec-queue §4). */
data class PlaybackChoices(
    /** Previous goes back to the start of a song already well under way. */
    val previousRestarts: Boolean = false,
    val fade: PlayFade = PlayFade.Gentle,
    /** Sound comes up gently after a seek instead of starting mid-wave. */
    val softSeek: Boolean = true,
    /** On a headset's one button, two presses are next and three previous. */
    val headsetPresses: Boolean = true,
    /** Files with more than 16 bits keep them; read when the player is made. */
    val fullDepth: Boolean = true,
)

/** The playback settings, shared by the settings page and the player. */
class PlaybackStore(context: Context) {
    private val preferences = context.getSharedPreferences("playback", Context.MODE_PRIVATE)

    fun load(): PlaybackChoices {
        val defaults = PlaybackChoices()
        val fade = preferences.getString(FADE, null)
        return PlaybackChoices(
            previousRestarts = preferences.getBoolean(PREVIOUS_RESTARTS, defaults.previousRestarts),
            fade = PlayFade.entries.firstOrNull { it.name == fade } ?: defaults.fade,
            softSeek = preferences.getBoolean(SOFT_SEEK, defaults.softSeek),
            headsetPresses = preferences.getBoolean(HEADSET_PRESSES, defaults.headsetPresses),
            fullDepth = preferences.getBoolean(FULL_DEPTH, defaults.fullDepth),
        )
    }

    fun save(choices: PlaybackChoices) {
        preferences.edit()
            .putBoolean(PREVIOUS_RESTARTS, choices.previousRestarts)
            .putString(FADE, choices.fade.name)
            .putBoolean(SOFT_SEEK, choices.softSeek)
            .putBoolean(HEADSET_PRESSES, choices.headsetPresses)
            .putBoolean(FULL_DEPTH, choices.fullDepth)
            .apply()
    }

    private companion object {
        const val PREVIOUS_RESTARTS = "previous_restarts"
        const val FADE = "fade"
        const val SOFT_SEEK = "soft_seek"
        const val HEADSET_PRESSES = "headset_presses"
        const val FULL_DEPTH = "full_depth"
    }
}
