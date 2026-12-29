package dev.nocturne.player.ui

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator

private const val LIGHT_MS = 20L
private const val LIGHT_AMPLITUDE = 140
private const val STRONG_MS = 45L
private const val STRONG_AMPLITUDE = 255

/** The buzz as the side grip reaches each new letter, month or year. */
enum class LetterBuzz(
    val label: String,
    /** How long the motor runs, and how hard where it can be told; nothing when off. */
    val millis: Long,
    val amplitude: Int,
) {
    Off("Off", 0L, 0),
    Light("Light", LIGHT_MS, LIGHT_AMPLITUDE),
    Strong("Strong", STRONG_MS, STRONG_AMPLITUDE),
    ;

    /**
     * Drives the motor itself, as media: the phone's touch feedback does nothing
     * when that is switched off or silenced, and can be too faint to feel. A
     * short buzz with nothing said about it counts as touch feedback again.
     */
    fun play(context: Context) {
        if (this == Off) return
        val motor = context.getSystemService(Vibrator::class.java) ?: return
        val strength = if (motor.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
        motor.vibrateAsMedia(VibrationEffect.createOneShot(millis, strength))
    }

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

private fun Vibrator.vibrateAsMedia(effect: VibrationEffect) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
    } else {
        @Suppress("DEPRECATION") // how it was said before Android 13
        vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
    }
}

/** Whether pulling the grip out to the left goes on to second letters. */
object SecondLetter {
    private const val KEY = "second_letter"

    fun saved(context: Context): Boolean = store(context).getBoolean(KEY, false)

    fun save(
        context: Context,
        on: Boolean,
    ) {
        store(context).edit().putBoolean(KEY, on).apply()
    }

    private fun store(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)
}

/** Whether going from [previous] to [next] is reaching somewhere new. The first touch is not. */
fun reachesNewLetter(
    previous: String?,
    next: String?,
): Boolean = previous != null && next != null && previous != next
