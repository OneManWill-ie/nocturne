@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import dev.nocturne.dsp.GainRamp
import dev.nocturne.dsp.PcmKind
import dev.nocturne.dsp.scalePcm
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Applies ReplayGain to decoded audio on its way into [sink]. */
internal class GainSink(
    sink: AudioSink,
    private val streams: LoudnessStreams,
    private val book: LoudnessBook,
) : ForwardingAudioSink(sink) {
    private var kind: PcmKind? = null
    private var channels = 0
    private var rampFrames = 0
    private val ramp = GainRamp()
    private var fresh = true

    // The sink may take a buffer in pieces, and must be offered the same one until it has it all.
    private var source: ByteBuffer? = null
    private var pending: ByteBuffer? = null
    private var scratch: ByteBuffer = ByteBuffer.allocateDirect(0)

    override fun configure(
        inputFormat: Format,
        specifiedBufferSize: Int,
        outputChannels: IntArray?,
    ) {
        kind = if (inputFormat.sampleMimeType == MimeTypes.AUDIO_RAW) pcmKind(inputFormat.pcmEncoding) else null
        channels = inputFormat.channelCount
        rampFrames = inputFormat.sampleRate / RAMPS_PER_SECOND
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
    }

    override fun handleBuffer(
        buffer: ByteBuffer,
        presentationTimeUs: Long,
        encodedAccessUnitCount: Int,
    ): Boolean {
        if (source !== buffer) {
            source = buffer
            pending = scaled(buffer, presentationTimeUs)
        }
        val offered = pending ?: buffer
        val taken = super.handleBuffer(offered, presentationTimeUs, encodedAccessUnitCount)
        if (taken) {
            if (offered !== buffer) buffer.position(buffer.limit())
            forget()
        }
        return taken
    }

    override fun flush() {
        forget()
        fresh = true
        super.flush()
    }

    override fun reset() {
        forget()
        fresh = true
        super.reset()
    }

    private fun forget() {
        source = null
        pending = null
    }

    /** A scaled copy of [buffer], or null when it can pass through as it is. */
    private fun scaled(
        buffer: ByteBuffer,
        timeUs: Long,
    ): ByteBuffer? {
        val format = kind
        val stream = streams.at(timeUs)
        if (format == null || stream == null) return null
        val gain = book.gain(stream)
        // Nothing has been heard since a flush, so there is nothing to glide from.
        if (fresh) ramp.jumpTo(gain) else ramp.glideTo(gain, rampFrames)
        fresh = false
        return if (ramp.isIdle) null else scaledCopy(buffer, format)
    }

    private fun scaledCopy(
        buffer: ByteBuffer,
        format: PcmKind,
    ): ByteBuffer {
        if (scratch.capacity() < buffer.remaining()) {
            scratch = ByteBuffer.allocateDirect(buffer.remaining()).order(ByteOrder.nativeOrder())
        }
        scalePcm(buffer, scratch, format, channels, ramp)
        return scratch
    }

    private fun pcmKind(encoding: Int): PcmKind? =
        when (encoding) {
            C.ENCODING_PCM_16BIT -> PcmKind.Int16
            C.ENCODING_PCM_24BIT -> PcmKind.Int24
            C.ENCODING_PCM_32BIT -> PcmKind.Int32
            C.ENCODING_PCM_FLOAT -> PcmKind.Float32
            else -> null
        }

    private companion object {
        /** A 50 ms glide between two gains (spec-replaygain §3). */
        const val RAMPS_PER_SECOND = 20
    }
}
