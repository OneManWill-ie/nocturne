@file:Suppress("MagicNumber") // a turn is two pi

package dev.nocturne.dsp.analysis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A fast Fourier transform of one fixed power-of-two size, in place. */
internal class Fft(private val size: Int) {
    private val cosines = DoubleArray(size / 2) { cos(-2 * PI * it / size) }
    private val sines = DoubleArray(size / 2) { sin(-2 * PI * it / size) }

    fun run(
        real: DoubleArray,
        imaginary: DoubleArray,
    ) {
        order(real, imaginary)
        var span = 2
        while (span <= size) {
            val half = span / 2
            val step = size / span
            for (start in 0 until size step span) {
                for (i in 0 until half) {
                    val a = start + i
                    val b = a + half
                    val re = real[b] * cosines[i * step] - imaginary[b] * sines[i * step]
                    val im = real[b] * sines[i * step] + imaginary[b] * cosines[i * step]
                    real[b] = real[a] - re
                    imaginary[b] = imaginary[a] - im
                    real[a] += re
                    imaginary[a] += im
                }
            }
            span *= 2
        }
    }

    /** Into bit-reversed order, which the butterflies expect. */
    private fun order(
        real: DoubleArray,
        imaginary: DoubleArray,
    ) {
        var j = 0
        for (i in 1 until size) {
            var bit = size shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                real[i] = real[j].also { real[j] = real[i] }
                imaginary[i] = imaginary[j].also { imaginary[j] = imaginary[i] }
            }
        }
    }
}
