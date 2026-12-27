@file:Suppress("MagicNumber") // full scale and the DR meter's own figures

package dev.nocturne.dsp.analysis

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One channel's peak, average, offset, clipping and dynamic range. */
internal class ChannelMeter(private val sampleRate: Int) {
    private var count = 0L
    private var sum = 0.0
    private var squares = 0.0
    var peak = 0.0
        private set
    var peakAt = 0L
        private set
    var clippedRuns = 0
        private set
    private var atFull = 0

    // Three-second blocks, for the dynamic range.
    private val blockSize = sampleRate * BLOCK_SECONDS
    private var blockCount = 0
    private var blockSquares = 0.0
    private var blockPeak = 0.0
    private val blockPowers = ArrayList<Double>()
    private val blockPeaks = ArrayList<Double>()

    fun add(sample: Float) {
        val value = sample.toDouble()
        val size = abs(value)
        sum += value
        squares += value * value
        if (size > peak) {
            peak = size
            peakAt = count
        }
        atFull = if (size >= FULL_SCALE) atFull + 1 else 0
        if (atFull == CLIPPED) clippedRuns++
        blockSquares += value * value
        if (size > blockPeak) blockPeak = size
        if (++blockCount == blockSize) endBlock()
        count++
    }

    private fun endBlock() {
        // Twice the mean square, so that a full-scale sine measures 0 dB.
        blockPowers.add(2 * blockSquares / blockCount)
        blockPeaks.add(blockPeak)
        blockCount = 0
        blockSquares = 0.0
        blockPeak = 0.0
    }

    val offset: Double get() = if (count > 0) sum / count else 0.0

    val meanSquare: Double get() = if (count > 0) squares / count else 0.0

    fun levels(): ChannelLevels = ChannelLevels(amplitudeDb(peak), powerDb(meanSquare), dynamicRange())

    /**
     * The second-highest block peak over the average of the loudest fifth of the
     * blocks, as the DR Loudness War meter has it.
     */
    fun dynamicRange(): Int? {
        // A last block of under a second says too little to count, unless it is all there is.
        if (blockCount >= sampleRate || (blockPowers.isEmpty() && blockCount > 0)) endBlock()
        val loudest = blockPowers.sortedDescending().take((blockPowers.size / LOUDEST_FIFTH).coerceAtLeast(1))
        val level = if (loudest.isEmpty()) 0.0 else sqrt(loudest.average())
        val peaks = blockPeaks.sortedDescending()
        val top = peaks.getOrNull(1) ?: peaks.firstOrNull() ?: 0.0
        return if (level < QUIETEST || top <= 0) null else (amplitudeDb(top) - amplitudeDb(level)).roundToInt()
    }

    private companion object {
        const val FULL_SCALE = 0.9999
        const val CLIPPED = 3
        const val BLOCK_SECONDS = 3
        const val LOUDEST_FIFTH = 5
        const val QUIETEST = 1e-4
    }
}
