package dev.nocturne.dsp.analysis

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Measures a song fed to it a piece at a time. Sound with more than two
 * channels is judged by its first two, the front pair.
 */
class AudioAnalyzer(
    private val sampleRate: Int,
    /** How many channels the samples given to [add] are interleaved as. */
    private val channels: Int,
) {
    private val used = channels.coerceAtMost(2)
    private val meters = Array(used) { ChannelMeter(sampleRate) }
    private val truePeaks = Array(used) { TruePeakMeter(sampleRate) }
    private val loudness = LoudnessMeter(sampleRate, used)
    private val silence = SilenceMeter(sampleRate)
    private val stereo = StereoMeter()
    private val spectrum = SpectrumMeter(sampleRate, used)
    private var frames = 0L

    /** [count] frames from the start of [samples], full scale at ±1. */
    fun add(
        samples: FloatArray,
        count: Int,
    ) {
        for (frame in 0 until count) {
            val at = frame * channels
            for (channel in 0 until used) take(channel, samples[at + channel])
            if (used > 1) stereo.add(samples[at], samples[at + 1])
            loudness.endFrame()
            silence.endFrame()
            spectrum.endFrame()
        }
        frames += count
    }

    private fun take(
        channel: Int,
        sample: Float,
    ) {
        meters[channel].add(sample)
        truePeaks[channel].add(sample)
        loudness.add(channel, sample)
        silence.add(abs(sample))
        spectrum.add(channel, sample)
    }

    /** What it all came to; nothing more can be added afterwards. */
    fun finish(): Analysis {
        spectrum.finish()
        val levels = meters.map { it.levels() }
        val peak = meters.maxBy { it.peak }
        val truePeak = truePeaks.maxBy { it.peak }
        val ranges = levels.mapNotNull { it.dynamicRange }
        return Analysis(
            sampleRate = sampleRate,
            channels = channels,
            frames = frames,
            levels = levels,
            peak = Moment(amplitudeDb(peak.peak), seconds(peak.peakAt)),
            truePeak = Moment(amplitudeDb(truePeak.peak), seconds(truePeak.peakAt)),
            dcOffsetPercent = meters.map { abs(it.offset) }.max() * PERCENT,
            rmsDb = powerDb(meters.map { it.meanSquare }.average()),
            dynamicRange = ranges.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            loudness = loudness.loudness(),
            silence = silence.silence(),
            stereo = if (used > 1) stereo.stereo() else null,
            bands = spectrum.bands(),
            cutoffHz = spectrum.cutoffHz(),
            clippedRuns = meters.sumOf { it.clippedRuns },
            spectrogram = spectrum.spectrogram(),
        )
    }

    private fun seconds(frame: Long): Double = frame.toDouble() / sampleRate

    private companion object {
        const val PERCENT = 100.0
    }
}
