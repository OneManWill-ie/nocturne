@file:Suppress("MagicNumber") // filter sizes and sample rates

package dev.nocturne.dsp.analysis

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The peak the waveform reaches between its samples, found by working out the
 * points in between (four of them below 96 kHz, as ITU-R BS.1770 asks).
 */
internal class TruePeakMeter(sampleRate: Int) {
    private val times =
        when {
            sampleRate < 96_000 -> 4
            sampleRate < 192_000 -> 2
            else -> 1
        }

    /** A windowed sinc for each in-between point. */
    private val filters =
        Array(times - 1) { phase ->
            val ahead = (phase + 1).toDouble() / times
            val taps =
                DoubleArray(TAPS) { tap ->
                    val x = tap - (TAPS / 2 - 1) - ahead
                    sin(PI * x) / (PI * x) * (0.5 + 0.5 * cos(PI * x / (TAPS / 2)))
                }
            val total = taps.sum()
            DoubleArray(TAPS) { taps[it] / total }
        }

    private val recent = DoubleArray(TAPS * 2)
    private var at = 0
    private var count = 0L
    var peak = 0.0
        private set
    var peakAt = 0L
        private set

    fun add(sample: Float) {
        // Kept twice over, so the last TAPS are always in one run.
        recent[at] = sample.toDouble()
        recent[at + TAPS] = sample.toDouble()
        at = (at + 1) % TAPS
        note(abs(sample.toDouble()), count)
        for (filter in filters) {
            var value = 0.0
            for (tap in 0 until TAPS) value += filter[tap] * recent[at + tap]
            note(abs(value), (count - TAPS / 2).coerceAtLeast(0))
        }
        count++
    }

    private fun note(
        value: Double,
        where: Long,
    ) {
        if (value > peak) {
            peak = value
            peakAt = where
        }
    }

    private companion object {
        const val TAPS = 16
    }
}
