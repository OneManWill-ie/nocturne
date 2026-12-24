package dev.nocturne.playback.sleep

/** When playback is to stop by itself. */
data class Sleep(
    /** On the since-boot clock; null to stop when the current song ends. */
    val deadline: Long?,
    /** When the time is up, let the song finish first. */
    val finishSong: Boolean = false,
    /** How long the volume falls before a stop in mid-song. */
    val fadeMs: Long = 0,
) {
    fun remainingMs(now: Long): Long? = deadline?.let { (it - now).coerceAtLeast(0) }

    fun step(now: Long): SleepStep =
        when {
            deadline == null -> SleepStep.StopAfterSong
            now < deadline -> SleepStep.Wait
            finishSong -> SleepStep.StopAfterSong
            else -> SleepStep.StopNow
        }

    /** 1 until the fade begins, then down to silence. A song left to finish isn't faded. */
    fun volume(now: Long): Float {
        val left = remainingMs(now)
        val fades = !finishSong && fadeMs > 0
        if (!fades || left == null || left >= fadeMs) return 1f
        return left.toFloat() / fadeMs
    }

    /** How long to wait before looking again: often while fading. */
    fun waitMs(now: Long): Long {
        val left = remainingMs(now) ?: return WAIT_MS
        val untilFade = if (finishSong) left else left - fadeMs
        return if (untilFade > 0) minOf(untilFade, WAIT_MS) else FADE_STEP_MS
    }

    private companion object {
        const val WAIT_MS = 1_000L
        const val FADE_STEP_MS = 100L
    }
}

enum class SleepStep { Wait, StopAfterSong, StopNow }
