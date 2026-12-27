@file:Suppress("MagicNumber") // the picture's size

package dev.nocturne.dsp.analysis

import kotlin.math.exp
import kotlin.math.ln

/**
 * Gathers transforms into columns. When there get to be too many, neighbours
 * are merged, so a song and an hour-long mix both end up a sensible width.
 */
internal class SpectrogramBuilder(
    private val sampleRate: Int,
    private val size: Int,
    private val channels: Int,
) {
    private val highest = sampleRate / 2.0

    /** The first and last bin each row takes in, rows spaced evenly by octave. */
    private val spans: Array<IntRange> =
        Array(ROWS) { row ->
            val from = (hzAt(row.toDouble() / ROWS) * size / sampleRate).toInt()
            val to = (hzAt((row + 1.0) / ROWS) * size / sampleRate).toInt()
            from.coerceIn(1, size / 2)..to.coerceIn(from.coerceIn(1, size / 2), size / 2)
        }

    private val columns = ArrayList<Array<FloatArray>>()
    private var perColumn = 1
    private var pending = 0
    private var column = Array(channels) { FloatArray(ROWS) }

    private fun hzAt(part: Double): Double = exp(ln(LOWEST) + (ln(highest) - ln(LOWEST)) * part)

    fun add(power: Array<DoubleArray>) {
        for (channel in 0 until channels) {
            for (row in 0 until ROWS) {
                var most = 0.0
                for (k in spans[row]) if (power[channel][k] > most) most = power[channel][k]
                column[channel][row] += most.toFloat()
            }
        }
        if (++pending == perColumn) store()
    }

    private fun store() {
        for (channel in column) for (row in 0 until ROWS) channel[row] /= pending.toFloat()
        columns.add(column)
        column = Array(channels) { FloatArray(ROWS) }
        pending = 0
        if (columns.size == MOST_COLUMNS) halve()
    }

    private fun halve() {
        val merged =
            List(columns.size / 2) { at ->
                val a = columns[at * 2]
                val b = columns[at * 2 + 1]
                Array(channels) { c -> FloatArray(ROWS) { (a[c][it] + b[c][it]) / 2 } }
            }
        columns.clear()
        columns.addAll(merged)
        perColumn *= 2
    }

    fun build(): Spectrogram {
        if (pending > 0) store()
        val width = columns.size

        fun view(value: (Array<FloatArray>, Int) -> Float) =
            FloatArray(width * ROWS) { at ->
                powerDb(value(columns[at / ROWS], at % ROWS).toDouble()).toFloat()
            }
        return Spectrogram(
            columns = width,
            rows = ROWS,
            secondsPerColumn = perColumn.toDouble() * size / sampleRate,
            lowestHz = LOWEST,
            highestHz = highest,
            both = view { c, row -> if (channels > 1) (c[0][row] + c[1][row]) / 2 else c[0][row] },
            left = view { c, row -> c[0][row] },
            right = if (channels > 1) view { c, row -> c[1][row] } else null,
        )
    }

    private companion object {
        const val ROWS = 128
        const val LOWEST = 20.0
        const val MOST_COLUMNS = 1024
    }
}
