@file:Suppress("MagicNumber") // transform sizes, band edges and thresholds

package dev.nocturne.dsp.analysis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow

/** What pitches are in the sound: band by band, how high it reaches, and over time. */
internal class SpectrumMeter(
    private val sampleRate: Int,
    private val channels: Int,
) {
    private val fft = Fft(SIZE)

    // Blackman-Harris: a loud tone leaks little enough not to pass for higher pitches.
    private val window =
        DoubleArray(SIZE) {
            val turn = 2 * PI * it / SIZE
            0.35875 - 0.48829 * cos(turn) + 0.14128 * cos(2 * turn) - 0.01168 * cos(3 * turn)
        }

    /** Scales a full-scale sine to 1. */
    private val scale = (2 / window.sum()).pow(2)
    private val frames = Array(2) { DoubleArray(SIZE) }
    private var filled = 0
    private var transforms = 0
    private val real = DoubleArray(SIZE)
    private val imaginary = DoubleArray(SIZE)
    private val power = Array(2) { DoubleArray(BINS) }
    private val totals = DoubleArray(BINS)
    private val heard = IntArray(BINS)
    private val history = SpectrogramBuilder(sampleRate, SIZE, channels)

    fun add(
        channel: Int,
        sample: Float,
    ) {
        frames[channel][filled] = sample.toDouble()
    }

    fun endFrame() {
        if (++filled == SIZE) transform()
    }

    private fun transform() {
        // Two real channels go through one complex transform, and are told apart after.
        for (i in 0 until SIZE) {
            real[i] = if (i < filled) frames[0][i] * window[i] else 0.0
            imaginary[i] = if (i < filled && channels > 1) frames[1][i] * window[i] else 0.0
        }
        fft.run(real, imaginary)
        for (k in 0 until BINS) {
            val mirror = (SIZE - k) % SIZE
            val leftReal = (real[k] + real[mirror]) / 2
            val leftImaginary = (imaginary[k] - imaginary[mirror]) / 2
            val rightReal = (imaginary[k] + imaginary[mirror]) / 2
            val rightImaginary = (real[mirror] - real[k]) / 2
            power[0][k] = (leftReal * leftReal + leftImaginary * leftImaginary) * scale
            power[1][k] = (rightReal * rightReal + rightImaginary * rightImaginary) * scale
            val mean = if (channels > 1) (power[0][k] + power[1][k]) / 2 else power[0][k]
            totals[k] += mean
            if (mean > AUDIBLE) heard[k]++
        }
        history.add(power)
        transforms++
        filled = 0
    }

    /** Called once, when there is no more. */
    fun finish() {
        // A part-filled window ends in a step that splashes across every pitch,
        // so it counts only when there is nothing else.
        if (filled > 0 && transforms == 0) transform()
    }

    fun bands(): Bands {
        val all = totals.sum()

        fun share(
            from: Double,
            to: Double,
        ): Double {
            var sum = 0.0
            for (k in 0 until BINS) if (hz(k) >= from && hz(k) < to) sum += totals[k]
            return if (all > 0) powerDb(sum / all) else SILENT_DB
        }
        return Bands(share(0.0, 20.0), share(20.0, 250.0), share(250.0, 4000.0), share(4000.0, sampleRate.toDouble()))
    }

    /** The highest pitch that is there for more than a stray moment. */
    fun cutoffHz(): Double? {
        val least = (transforms / STRAY).coerceAtLeast(1)
        return (BINS - 1 downTo 1).firstOrNull { heard[it] >= least }?.let(::hz)
    }

    fun spectrogram(): Spectrogram = history.build()

    private fun hz(bin: Int): Double = bin.toDouble() * sampleRate / SIZE

    private companion object {
        const val SIZE = 4096
        const val BINS = SIZE / 2 + 1

        /** -100 dBFS. */
        const val AUDIBLE = 1e-10
        const val STRAY = 200
    }
}
