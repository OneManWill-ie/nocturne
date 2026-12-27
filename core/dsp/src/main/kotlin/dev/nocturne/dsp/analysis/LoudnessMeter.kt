@file:Suppress("MagicNumber") // ITU-R BS.1770 and EBU R128 set every one of these

package dev.nocturne.dsp.analysis

import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.tan

/** A second-order filter. */
private class Biquad(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double,
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun run(input: Double): Double {
        val output = b0 * input + z1
        z1 = b1 * input - a1 * output + z2
        z2 = b2 * input - a2 * output
        return output
    }
}

/** The "K" weighting at any sample rate: a lift in the treble, then the deep bass rolled off. */
private class KWeighting(sampleRate: Int) {
    private val shelf: Biquad
    private val highPass: Biquad

    init {
        var k = tan(PI * 1681.974450955533 / sampleRate)
        var q = 0.7071752369554196
        val high = 10.0.pow(3.999843853973347 / 20)
        val band = high.pow(0.4996667741545416)
        var a0 = 1 + k / q + k * k
        shelf =
            Biquad(
                (high + band * k / q + k * k) / a0,
                2 * (k * k - high) / a0,
                (high - band * k / q + k * k) / a0,
                2 * (k * k - 1) / a0,
                (1 - k / q + k * k) / a0,
            )
        k = tan(PI * 38.13547087602444 / sampleRate)
        q = 0.5003270373238773
        a0 = 1 + k / q + k * k
        highPass = Biquad(1.0, -2.0, 1.0, 2 * (k * k - 1) / a0, (1 - k / q + k * k) / a0)
    }

    fun run(input: Double): Double = highPass.run(shelf.run(input))
}

/** Loudness over time, gathered a tenth of a second at a time. */
internal class LoudnessMeter(
    sampleRate: Int,
    channels: Int,
) {
    private val weighting = Array(channels) { KWeighting(sampleRate) }
    private val stepSize = sampleRate / STEPS_PER_SECOND
    private var inStep = 0
    private var energy = 0.0

    /** The mean weighted power of each tenth of a second, the channels summed. */
    private val steps = ArrayList<Double>()

    fun add(
        channel: Int,
        sample: Float,
    ) {
        val value = weighting[channel].run(sample.toDouble())
        energy += value * value
    }

    fun endFrame() {
        if (++inStep == stepSize) {
            steps.add(energy / stepSize)
            inStep = 0
            energy = 0.0
        }
    }

    fun loudness(): Loudness? {
        val momentary = windows(MOMENTARY_STEPS)
        val gated = momentary.filter { loud(it) > ABSOLUTE_GATE }
        if (gated.isEmpty()) return null
        val gate = loud(gated.average()) - RELATIVE_GATE
        val integrated = loud(gated.filter { loud(it) > gate }.average())
        val shortTerm = windows(SHORT_STEPS)
        val maxShortTerm = if (shortTerm.isEmpty()) null else loudest(shortTerm)
        return Loudness(integrated, range(shortTerm), loudest(momentary), maxShortTerm)
    }

    /** How far apart the quiet and loud passages are (EBU Tech 3342). */
    private fun range(shortTerm: List<Double>): Double {
        val heard = shortTerm.filter { loud(it) > ABSOLUTE_GATE }
        if (heard.isEmpty()) return 0.0
        val gate = loud(heard.average()) - RANGE_GATE
        val kept = heard.map(::loud).filter { it > gate }.sorted()
        return if (kept.isEmpty()) 0.0 else at(kept, HIGH_POINT) - at(kept, LOW_POINT)
    }

    private fun at(
        sorted: List<Double>,
        part: Double,
    ): Double = sorted[((sorted.size - 1) * part + 0.5).toInt()]

    /** The mean power of every run of [length] steps. */
    private fun windows(length: Int): List<Double> {
        if (steps.size < length) return emptyList()
        var sum = 0.0
        val out = ArrayList<Double>(steps.size - length + 1)
        for (i in steps.indices) {
            sum += steps[i]
            if (i >= length) sum -= steps[i - length]
            if (i >= length - 1) out.add((sum / length).coerceAtLeast(0.0))
        }
        return out
    }

    private fun loudest(powers: List<Double>): Moment {
        var best = 0
        for (i in powers.indices) if (powers[i] > powers[best]) best = i
        return Moment(loud(powers[best]), best.toDouble() / STEPS_PER_SECOND)
    }

    private fun loud(power: Double): Double = if (power > 0) OFFSET + 10 * log10(power) else SILENT_DB

    private companion object {
        const val STEPS_PER_SECOND = 10
        const val MOMENTARY_STEPS = 4
        const val SHORT_STEPS = 30
        const val OFFSET = -0.691
        const val ABSOLUTE_GATE = -70.0
        const val RELATIVE_GATE = 10.0
        const val RANGE_GATE = 20.0
        const val LOW_POINT = 0.10
        const val HIGH_POINT = 0.95
    }
}
