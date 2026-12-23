@file:Suppress("MagicNumber") // the threshold tables ARE the spec (spec-ratings §2/§3)

package dev.nocturne.library.tags

/**
 * Star (0-5) ↔ container rating mappings (spec-ratings §2/§3).
 * Read conventions: POPM email-agnostic (max of all frames wins);
 * Vorbis RATING scale-sniffed; MP4 rtng is 0-100.
 * Write values (M6): WMP-compatible POPM for interop; Vorbis RATING 1-5,
 * the convention of the user's library.
 */
object Ratings {
    const val MAX_STARS = 5

    private val POPM_WRITE = intArrayOf(1, 64, 128, 196, 255)

    /** POPM byte → stars. 0 = unrated; WMP-compatible thresholds. */
    fun popmToStars(byte: Int): Int =
        when {
            byte <= 0 -> 0
            byte <= 31 -> 1
            byte <= 95 -> 2
            byte <= 159 -> 3
            byte <= 223 -> 4
            else -> MAX_STARS
        }

    /** Stars → POPM write byte (M6). */
    fun starsToPopm(stars: Int): Int = if (stars in 1..MAX_STARS) POPM_WRITE[stars - 1] else 0

    /**
     * Vorbis RATING → stars, scale-sniffing: 1-5 are stars as-is (the user's
     * library convention), 6-10 a 0-10 scale, anything larger 0-100.
     */
    fun vorbisToStars(value: Int): Int =
        when {
            value <= 0 -> 0
            value <= MAX_STARS -> value
            value <= 10 -> Math.round(value * 0.5f)
            value <= 100 -> Math.round(value * 0.05f).coerceAtMost(MAX_STARS)
            else -> MAX_STARS
        }

    /** Stars → Vorbis RATING write value (1-5, matching the user's library) (M6). */
    fun starsToVorbis(stars: Int): Int = stars.coerceIn(0, MAX_STARS)

    /** MP4 rtng (0-100) → stars. */
    fun mp4ToStars(value: Int): Int = Math.round(value * 0.05f).coerceAtMost(MAX_STARS)

    /** Stars → MP4 rtng write value (M6). */
    fun starsToMp4(stars: Int): Int = stars.coerceIn(0, MAX_STARS) * 20
}
