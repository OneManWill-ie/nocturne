@file:Suppress("MagicNumber") // sample widths and full-scale values

package dev.nocturne.dsp

import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class PcmKind(val bytes: Int) { Int16(2), Int24(3), Int32(4), Float32(4) }

/** A gain that moves in a straight line to a new value, so changes don't click. */
class GainRamp {
    var current = 1f
        private set
    private var target = 1f
    private var step = 0f
    private var framesLeft = 0

    /** True when samples would come out unchanged. */
    val isIdle: Boolean get() = framesLeft == 0 && current == 1f

    fun jumpTo(gain: Float) {
        current = gain
        target = gain
        framesLeft = 0
    }

    fun glideTo(
        gain: Float,
        frames: Int,
    ) {
        if (gain == target) return
        if (frames <= 0) return jumpTo(gain)
        target = gain
        framesLeft = frames
        step = (gain - current) / frames
    }

    /** The gain for the next frame. */
    fun next(): Float {
        if (framesLeft > 0) {
            framesLeft--
            current = if (framesLeft == 0) target else current + step
        }
        return current
    }
}

/**
 * Reads the interleaved little-endian samples between [input]'s position and
 * limit, leaving it untouched, and returns them scaled in a new position in
 * [output], clamped to full scale.
 */
fun scalePcm(
    input: ByteBuffer,
    output: ByteBuffer,
    kind: PcmKind,
    channels: Int,
    ramp: GainRamp,
) {
    val source = input.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    output.clear()
    output.order(ByteOrder.LITTLE_ENDIAN)
    val frameBytes = kind.bytes * channels
    while (source.remaining() >= frameBytes) {
        val gain = ramp.next()
        repeat(channels) { scaleSample(source, output, kind, gain) }
    }
    output.flip()
}

private fun scaleSample(
    source: ByteBuffer,
    output: ByteBuffer,
    kind: PcmKind,
    gain: Float,
) {
    when (kind) {
        PcmKind.Int16 -> output.putShort(clamp(source.getShort() * gain.toDouble(), 1L shl 15).toInt().toShort())
        PcmKind.Int24 -> {
            val low = source.get().toInt() and 0xFF
            val middle = source.get().toInt() and 0xFF
            val value = low or (middle shl 8) or (source.get().toInt() shl 16)
            val scaled = clamp(value * gain.toDouble(), 1L shl 23).toInt()
            output.put(scaled.toByte()).put((scaled shr 8).toByte()).put((scaled shr 16).toByte())
        }
        PcmKind.Int32 -> output.putInt(clamp(source.getInt() * gain.toDouble(), 1L shl 31).toInt())
        PcmKind.Float32 -> output.putFloat((source.getFloat() * gain).coerceIn(-1f, 1f))
    }
}

private fun clamp(
    value: Double,
    fullScale: Long,
): Long = Math.round(value).coerceIn(-fullScale, fullScale - 1)
