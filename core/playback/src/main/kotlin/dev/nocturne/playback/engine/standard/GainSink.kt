@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.engine.standard

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import dev.nocturne.dsp.GainRamp
import dev.nocturne.dsp.PcmKind
import dev.nocturne.dsp.scalePcm
import dev.nocturne.playback.engine.LoudnessBook
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Applies ReplayGain to decoded audio on its way into [sink], and cuts the
 * junk off the end of Ogg tracks so that one runs into the next.
 */
internal class GainSink(
    sink: AudioSink,
    private val streams: LoudnessStreams,
    private val book: LoudnessBook,
) : ForwardingAudioSink(sink) {
    private var kind: PcmKind? = null
    private var channels = 0
    private var rampFrames = 0
    private var sampleRate = 0
    private var frameBytes = 0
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
        sampleRate = inputFormat.sampleRate
        frameBytes = if (kind == null) 0 else Util.getPcmFrameSize(inputFormat.pcmEncoding, channels)
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
    }

    override fun handleBuffer(
        buffer: ByteBuffer,
        presentationTimeUs: Long,
        encodedAccessUnitCount: Int,
    ): Boolean {
        if (source !== buffer) {
            source = buffer
            pending = prepared(buffer, presentationTimeUs)
        }
        val offered = pending ?: buffer
        // Trimmed away entirely: there is nothing to hand on.
        val taken = !offered.hasRemaining() || super.handleBuffer(offered, presentationTimeUs, encodedAccessUnitCount)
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

    /** What to play in place of [buffer], or null when it can pass through as it is. */
    private fun prepared(
        buffer: ByteBuffer,
        timeUs: Long,
    ): ByteBuffer? {
        val format = kind
        val stream = streams.at(timeUs)
        if (format == null || stream == null) return null
        val audio = trimmed(buffer, stream, timeUs)
        return scaled(audio ?: buffer, stream, format) ?: audio
    }

    /** A view of the part of [buffer] before its track's end, or null when it all is. */
    private fun trimmed(
        buffer: ByteBuffer,
        stream: LoudnessStream,
        timeUs: Long,
    ): ByteBuffer? {
        val frames = buffer.remaining() / frameBytes
        val keep = stream.length?.let { framesToKeep(it, timeUs - stream.offsetUs, frames, sampleRate) } ?: frames
        return if (keep == frames) {
            null
        } else {
            buffer.duplicate().order(buffer.order()).apply { limit(position() + keep * frameBytes) }
        }
    }

    /** A copy of [buffer] at the track's gain, or null when that leaves it as it is. */
    private fun scaled(
        buffer: ByteBuffer,
        stream: LoudnessStream,
        format: PcmKind,
    ): ByteBuffer? {
        val gain = book.gain(stream.id, stream.previousId, stream.nextId)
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
