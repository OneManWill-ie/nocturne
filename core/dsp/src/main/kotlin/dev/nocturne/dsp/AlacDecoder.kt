@file:Suppress(
    "MagicNumber",
    "ReturnCount",
    "TooManyFunctions",
    "LongMethod",
    "LongParameterList",
    "CyclomaticComplexMethod",
    "NestedBlockDepth",
) // a codec: bit widths and the reference's arithmetic are the content

package dev.nocturne.dsp

import java.nio.ByteBuffer

/**
 * Apple Lossless, one packet at a time: most Android devices have no decoder
 * of their own for it. Follows the format of Apple's published (Apache 2.0)
 * reference: adaptive Golomb-Rice residuals, an adaptive FIR predictor,
 * stereo mixing, and low bytes of deep samples sent uncompressed.
 *
 * [cookie] is the ALACSpecificConfig from the file.
 */
class AlacDecoder(cookie: ByteArray) {
    val frameLength: Int
    val bitDepth: Int
    val channels: Int
    val sampleRate: Int
    private val historyMult: Int
    private val initialHistory: Int
    private val riceLimit: Int

    /** Bytes of each output sample: 20-bit audio is left-justified in three. */
    val sampleBytes: Int

    private val residuals: IntArray
    private val mixed: Array<IntArray>
    private val shifted: IntArray

    init {
        require(cookie.size >= CONFIG_SIZE) { "ALAC config too short: ${cookie.size}" }
        val bytes = ByteBuffer.wrap(cookie)
        frameLength = bytes.getInt(0)
        bitDepth = cookie[5].toInt() and 0xFF
        historyMult = cookie[6].toInt() and 0xFF
        initialHistory = cookie[7].toInt() and 0xFF
        riceLimit = cookie[8].toInt() and 0xFF
        channels = cookie[9].toInt() and 0xFF
        sampleRate = bytes.getInt(20)
        require(frameLength in 1..MAX_FRAME_LENGTH) { "ALAC frame length $frameLength" }
        require(bitDepth == 16 || bitDepth == 20 || bitDepth == 24 || bitDepth == 32) { "ALAC bit depth $bitDepth" }
        require(channels in 1..MAX_CHANNELS) { "ALAC channels $channels" }
        sampleBytes = (bitDepth + 7) / 8
        residuals = IntArray(frameLength)
        mixed = Array(2) { IntArray(frameLength) }
        shifted = IntArray(frameLength * 2)
    }

    /** The most bytes one packet can decode to. */
    val maxOutputBytes: Int get() = frameLength * channels * sampleBytes

    /**
     * Decodes [packet] into [out] as interleaved little-endian PCM from
     * position 0, and returns the number of bytes written.
     */
    fun decode(
        packet: ByteArray,
        size: Int,
        out: ByteBuffer,
    ): Int {
        val bits = BitReader(packet, size)
        var channel = 0
        var frames = 0
        while (channel < channels && bits.left >= 3) {
            when (val tag = bits.read(3)) {
                SINGLE, PAIR, LFE -> {
                    val width = if (tag == PAIR) 2 else 1
                    require(channel + width <= channels) { "ALAC packet has too many channels" }
                    frames = element(bits, width, channel, out)
                    channel += width
                }
                DATA_STREAM -> skipData(bits)
                FILL -> skipFill(bits)
                END -> break
                else -> throw IllegalArgumentException("ALAC element $tag")
            }
        }
        require(channel == channels) { "ALAC packet has $channel of $channels channels" }
        return frames * channels * sampleBytes
    }

    private fun element(
        bits: BitReader,
        width: Int,
        first: Int,
        out: ByteBuffer,
    ): Int {
        bits.skip(4) // which instance this is
        require(bits.read(12) == 0) { "ALAC element header" }
        val partial = bits.read(1) == 1
        val shiftBytes = bits.read(2)
        val verbatim = bits.read(1) == 1
        val frames = if (partial) bits.read(32) else frameLength
        require(frames in 0..frameLength) { "ALAC frame of $frames samples" }

        var mixBits = 0
        var mixWeight = 0
        var shiftBits = 0
        if (verbatim) {
            for (i in 0 until frames) {
                for (c in 0 until width) mixed[c][i] = bits.readSigned(bitDepth)
            }
        } else {
            shiftBits = shiftBytes * 8
            // A stereo pair needs one more bit for the difference channel.
            val sampleBits = bitDepth - shiftBits + width - 1
            require(sampleBits in 1..32) { "ALAC sample width $sampleBits" }
            mixBits = bits.read(8)
            mixWeight = bits.read(8).toByte().toInt()
            val predictors = Array(width) { Predictor.read(bits) }

            val shiftedAt = bits.position
            bits.skip(shiftBits * width * frames)

            for (c in 0 until width) {
                residuals(bits, predictors[c], frames, sampleBits)
                predictors[c].rebuild(residuals, mixed[c], frames, sampleBits)
            }
            if (shiftBits > 0) {
                val after = bits.position
                bits.position = shiftedAt
                for (i in 0 until frames * width) shifted[i] = bits.read(shiftBits)
                bits.position = after
            }
        }
        write(out, width, first, frames, mixBits, mixWeight, shiftBits)
        return frames
    }

    /** The prediction errors of one channel, as adaptive Golomb-Rice codes. */
    private fun residuals(
        bits: BitReader,
        predictor: Predictor,
        count: Int,
        sampleBits: Int,
    ) {
        val rate = historyMult * predictor.rateFactor / 4
        var history = initialHistory
        var afterZeros = 0
        var i = 0
        while (i < count) {
            val k = minOf(31 - Integer.numberOfLeadingZeros((history ushr 9) + 3), riceLimit)
            val coded = golomb(bits, (1 shl k) - 1, k, sampleBits)
            val value = coded + afterZeros
            // Sign in the lowest bit: 0, -1, 1, -2, 2...
            residuals[i++] = (value ushr 1) xor -(value and 1)
            history = if (coded > CLAMP) CLAMP else rate * value + history - ((rate * history) ushr 9)
            afterZeros = 0
            // A very quiet stretch: the number of zeros follows.
            if (history shl 2 < 512 && i < count) {
                val zk = Integer.numberOfLeadingZeros(history) - 24 + ((history + 16) ushr 6)
                val m = ((1 shl zk) - 1) and ((1 shl riceLimit) - 1)
                val zeros = golomb(bits, m, zk, 16)
                require(zeros <= count - i) { "ALAC zero run too long" }
                residuals.fill(0, i, i + zeros)
                i += zeros
                afterZeros = if (zeros >= CLAMP) 0 else 1
                history = 0
            }
        }
    }

    /** One code: ones for the multiple of [m], then [k] bits; long ones are sent in [escapeBits] plain bits. */
    private fun golomb(
        bits: BitReader,
        m: Int,
        k: Int,
        escapeBits: Int,
    ): Int {
        val prefix = minOf(Integer.numberOfLeadingZeros(bits.peek(32).inv()), MAX_PREFIX)
        if (prefix >= MAX_PREFIX) {
            bits.skip(MAX_PREFIX)
            return bits.read(escapeBits)
        }
        bits.skip(prefix + 1)
        if (k == 1) return prefix
        val rest = bits.peek(k)
        return if (rest >= 2) {
            bits.skip(k)
            prefix * m + rest - 1
        } else {
            bits.skip(k - 1)
            prefix * m
        }
    }

    private class Predictor(
        val mode: Int,
        val shift: Int,
        val rateFactor: Int,
        val coefficients: IntArray,
    ) {
        fun rebuild(
            errors: IntArray,
            out: IntArray,
            count: Int,
            sampleBits: Int,
        ) {
            if (count == 0) return
            val spare = 32 - sampleBits
            if (mode != 0) firstOrder(errors, errors, count, spare)
            val order = coefficients.size
            if (order == 0) {
                errors.copyInto(out, 0, 0, count)
                return
            }
            if (order == FIRST_ORDER) {
                firstOrder(errors, out, count, spare)
                return
            }
            out[0] = errors[0]
            for (j in 1 until minOf(order + 1, count)) out[j] = (errors[j] + out[j - 1]) shl spare shr spare

            val half = if (shift > 0) 1 shl (shift - 1) else 0
            for (j in order + 1 until count) {
                val top = out[j - order - 1]
                var sum = 0
                for (k in 0 until order) sum += coefficients[k] * (out[j - 1 - k] - top)
                var error = errors[j]
                out[j] = (error + top + ((sum + half) shr shift)) shl spare shr spare
                // Nudge the coefficients towards what would have predicted this better.
                val direction = Integer.signum(error)
                if (direction == 0) continue
                var k = order - 1
                while (k >= 0) {
                    val difference = top - out[j - 1 - k]
                    val sign = Integer.signum(difference) * direction
                    coefficients[k] = (coefficients[k] - sign).toShort().toInt()
                    error -= (order - k) * ((sign * difference) shr shift)
                    if (error * direction <= 0) break
                    k--
                }
            }
        }

        private fun firstOrder(
            errors: IntArray,
            out: IntArray,
            count: Int,
            spare: Int,
        ) {
            var previous = errors[0]
            out[0] = previous
            for (j in 1 until count) {
                previous = (errors[j] + previous) shl spare shr spare
                out[j] = previous
            }
        }

        companion object {
            /** An order of 31 means plain differences. */
            private const val FIRST_ORDER = 31

            fun read(bits: BitReader): Predictor {
                val mode = bits.read(4)
                val shift = bits.read(4)
                val rateFactor = bits.read(3)
                val order = bits.read(5)
                return Predictor(mode, shift, rateFactor, IntArray(order) { bits.readSigned(16) })
            }
        }
    }

    private fun write(
        out: ByteBuffer,
        width: Int,
        first: Int,
        frames: Int,
        mixBits: Int,
        mixWeight: Int,
        shiftBits: Int,
    ) {
        val justify = sampleBytes * 8 - bitDepth
        val order = ORDER[channels - 1]
        for (i in 0 until frames) {
            var left = mixed[0][i]
            var right = if (width == 2) mixed[1][i] else 0
            if (width == 2 && mixWeight != 0) {
                val side = right
                left = left + side - ((mixWeight * side) shr mixBits)
                right = left - side
            }
            for (c in 0 until width) {
                var sample = if (c == 0) left else right
                if (shiftBits > 0) sample = (sample shl shiftBits) or shifted[i * width + c]
                sample = sample shl justify
                val at = (i * channels + order[first + c]) * sampleBytes
                for (b in 0 until sampleBytes) out.put(at + b, (sample shr (8 * b)).toByte())
            }
        }
    }

    private fun skipData(bits: BitReader) {
        bits.skip(4)
        val aligned = bits.read(1) == 1
        var count = bits.read(8)
        if (count == 255) count += bits.read(8)
        if (aligned) bits.align()
        bits.skip(count * 8)
    }

    private fun skipFill(bits: BitReader) {
        var count = bits.read(4)
        if (count == 15) count += bits.read(8) - 1
        bits.skip(count * 8)
    }

    /** Most significant bit first. */
    private class BitReader(private val bytes: ByteArray, size: Int) {
        private val end = size * 8
        var position = 0

        val left: Int get() = end - position

        /** The next [count] bits (at most 32) without taking them; zeros past the end. */
        fun peek(count: Int): Int {
            if (count == 0) return 0
            var window = 0L
            val start = position ushr 3
            for (i in 0 until 5) {
                val at = start + i
                window = (window shl 8) or (if (at < end ushr 3) (bytes[at].toLong() and 0xFF) else 0L)
            }
            return (window ushr (40 - (position and 7) - count)).toInt() and (-1 ushr (32 - count))
        }

        fun skip(count: Int) {
            require(count >= 0 && count <= left) { "ALAC packet cut short" }
            position += count
        }

        fun read(count: Int): Int {
            val value = peek(count)
            skip(count)
            return value
        }

        fun readSigned(count: Int): Int {
            val value = read(count)
            return value shl (32 - count) shr (32 - count)
        }

        fun align() {
            position = (position + 7) and 7.inv()
        }
    }

    private companion object {
        const val CONFIG_SIZE = 24
        const val MAX_FRAME_LENGTH = 65536
        const val MAX_CHANNELS = 8
        const val MAX_PREFIX = 9
        const val CLAMP = 0xFFFF

        const val SINGLE = 0
        const val PAIR = 1
        const val LFE = 3
        const val DATA_STREAM = 4
        const val FILL = 6
        const val END = 7

        /** Where each channel, in ALAC's centre-first order, goes in the usual WAV order. */
        val ORDER =
            arrayOf(
                intArrayOf(0),
                intArrayOf(0, 1),
                intArrayOf(2, 0, 1),
                intArrayOf(2, 0, 1, 3),
                intArrayOf(2, 0, 1, 3, 4),
                intArrayOf(2, 0, 1, 4, 5, 3),
                intArrayOf(2, 0, 1, 4, 5, 6, 3),
                intArrayOf(2, 6, 7, 0, 1, 4, 5, 3),
            )
    }
}
