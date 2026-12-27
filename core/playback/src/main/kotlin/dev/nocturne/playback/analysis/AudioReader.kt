@file:Suppress("MagicNumber") // sample widths and full-scale values

package dev.nocturne.playback.analysis

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import dev.nocturne.dsp.AlacDecoder
import dev.nocturne.playback.exceeds16Bits
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** What a file holds, and what its decoder turns it into. */
data class AudioShape(
    val mimeType: String,
    val sampleRate: Int,
    val channels: Int,
    /** "16-bit", "32-bit float" and the like; null until something has been decoded. */
    val decodedAs: String? = null,
    val durationMs: Long? = null,
)

/** Where a file's samples go as they are decoded. */
interface SampleSink {
    fun begin(shape: AudioShape)

    /** [count] interleaved frames from the start of [samples], full scale at ±1. */
    fun take(
        samples: FloatArray,
        count: Int,
    )

    /** False to give up part way. */
    fun wants(timeUs: Long): Boolean
}

/** The audio track of [path] without decoding any of it; null if Android can't open it. */
fun shapeOf(path: String): AudioShape? = opened(path) { _, format -> shape(format) }

/** Decodes the whole of [path] into [sink]; false if it couldn't be, or was given up. */
fun decodeAudio(
    path: String,
    sink: SampleSink,
): Boolean =
    opened(path) { extractor, format ->
        val alac =
            format.getString(MediaFormat.KEY_MIME) == ALAC &&
                MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.none { info ->
                    !info.isEncoder && info.supportedTypes.any { it.equals(ALAC, ignoreCase = true) }
                }
        if (alac) decodeAlac(extractor, format, sink) else decodeWithCodec(extractor, format, sink)
    } ?: false

private const val ALAC = "audio/alac"

/** Runs [use] on the first audio track, with the extractor set to read it. */
private fun <T> opened(
    path: String,
    use: (MediaExtractor, MediaFormat) -> T,
): T? {
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(path)
        val track =
            (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            }
        track?.let {
            extractor.selectTrack(it)
            use(extractor, extractor.getTrackFormat(it))
        }
    } catch (_: java.io.IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        // MediaCodec's way of saying a file is more than it can take.
        null
    } finally {
        extractor.release()
    }
}

private fun shape(format: MediaFormat) =
    AudioShape(
        mimeType = format.getString(MediaFormat.KEY_MIME).orEmpty(),
        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE),
        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
        durationMs =
            if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) / 1000 else null,
    )

private fun decodeAlac(
    extractor: MediaExtractor,
    format: MediaFormat,
    sink: SampleSink,
): Boolean {
    val cookie = requireNotNull(format.getByteBuffer("csd-0")) { "ALAC with no config" }
    val decoder = AlacDecoder(ByteArray(cookie.remaining()).also { cookie.duplicate().get(it) })
    val encoding =
        when (decoder.sampleBytes) {
            2 -> AudioFormat.ENCODING_PCM_16BIT
            3 -> AudioFormat.ENCODING_PCM_24BIT_PACKED
            else -> AudioFormat.ENCODING_PCM_32BIT
        }
    sink.begin(shape(format).copy(sampleRate = decoder.sampleRate, decodedAs = label(encoding)))
    val packet = ByteBuffer.allocate(decoder.maxOutputBytes + PACKET_SPARE)
    val bytes = ByteArray(packet.capacity())
    val out = ByteBuffer.allocate(decoder.maxOutputBytes).order(ByteOrder.LITTLE_ENDIAN)
    val samples = Samples(sink, decoder.channels, encoding)
    var size = extractor.readSampleData(packet, 0)
    var wanted = true
    while (size >= 0 && wanted) {
        packet.position(0)
        packet.get(bytes, 0, size)
        packet.clear()
        out.clear()
        out.limit(decoder.decode(bytes, size, out))
        out.position(0)
        samples.give(out)
        wanted = sink.wants(extractor.sampleTime)
        extractor.advance()
        size = extractor.readSampleData(packet, 0)
    }
    return wanted
}

private fun decodeWithCodec(
    extractor: MediaExtractor,
    format: MediaFormat,
    sink: SampleSink,
): Boolean {
    val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME).orEmpty())
    try {
        askForDepth(format)
        codec.configure(format, null, null, 0)
        codec.start()
        return Pump(codec, extractor, shape(format), sink).run()
    } finally {
        codec.release()
    }
}

/** Feeds a started [codec] from the extractor and drains it, to the end. */
private class Pump(
    private val codec: MediaCodec,
    private val extractor: MediaExtractor,
    private val source: AudioShape,
    private val sink: SampleSink,
) {
    private var fed = false
    private var samples: Samples? = null
    private val info = MediaCodec.BufferInfo()

    /** False if given up, or if the decoder stopped saying anything before the end. */
    fun run(): Boolean {
        var idle = 0
        var finished = false
        var wanted = true
        while (idle < MOST_IDLE && wanted && !finished) {
            if (!fed) feed()
            val index = codec.dequeueOutputBuffer(info, WAIT_US)
            if (index < 0) {
                idle++
            } else {
                idle = 0
                wanted = sink.wants(info.presentationTimeUs)
                if (wanted && info.size > 0) drain(index)
                codec.releaseOutputBuffer(index, false)
                finished = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            }
        }
        return wanted && finished && samples != null
    }

    private fun feed() {
        val index = codec.dequeueInputBuffer(WAIT_US)
        if (index < 0) return
        val buffer = codec.getInputBuffer(index) ?: return
        val size = extractor.readSampleData(buffer, 0)
        if (size < 0) {
            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            fed = true
        } else {
            codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
            extractor.advance()
        }
    }

    private fun drain(index: Int) {
        val buffer = codec.getOutputBuffer(index) ?: return
        buffer.position(info.offset)
        buffer.limit(info.offset + info.size)
        (samples ?: begin()).give(buffer.order(ByteOrder.nativeOrder()))
    }

    /** The output's own format is only certain once something has come out. */
    private fun begin(): Samples {
        val format = codec.outputFormat
        val encoding =
            if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }
        val shape =
            source.copy(
                sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                decodedAs = label(encoding),
            )
        sink.begin(shape)
        return Samples(sink, shape.channels, encoding).also { samples = it }
    }

    private companion object {
        const val WAIT_US = 10_000L

        /** Ten seconds of nothing at all. */
        const val MOST_IDLE = 1000
    }
}

/**
 * Asks the decoder for what playback asks it for, so that what is measured is
 * what is heard: float for a source with more than 16 bits, and 16-bit for the
 * rest (some decoders, asked for float there, say yes and hand over 16-bit).
 * Raw audio is left alone: its "decoder" passes the bytes straight through,
 * whatever it was asked to make of them.
 */
private fun askForDepth(format: MediaFormat) {
    val mimeType = format.getString(MediaFormat.KEY_MIME)
    if (mimeType == MediaFormat.MIMETYPE_AUDIO_RAW) return
    val setup =
        format.getByteBuffer("csd-0")?.let { data ->
            ByteArray(data.remaining()).also { data.duplicate().get(it) }
        }
    val deep = exceeds16Bits(mimeType, AudioFormat.ENCODING_INVALID, listOfNotNull(setup))
    val encoding = if (deep) AudioFormat.ENCODING_PCM_FLOAT else AudioFormat.ENCODING_PCM_16BIT
    format.setInteger(MediaFormat.KEY_PCM_ENCODING, encoding)
}

private const val PACKET_SPARE = 4096

private fun label(encoding: Int): String =
    when (encoding) {
        AudioFormat.ENCODING_PCM_FLOAT -> "32-bit float"
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit"
        AudioFormat.ENCODING_PCM_32BIT -> "32-bit"
        AudioFormat.ENCODING_PCM_8BIT -> "8-bit"
        else -> "16-bit"
    }

/** Turns a decoder's bytes into floats for the sink. */
private class Samples(
    private val sink: SampleSink,
    private val channels: Int,
    private val encoding: Int,
) {
    private var floats = FloatArray(0)

    fun give(bytes: ByteBuffer) {
        val width = width()
        val count = bytes.remaining() / (width * channels)
        if (floats.size < count * channels) floats = FloatArray(count * channels)
        for (i in 0 until count * channels) floats[i] = next(bytes)
        sink.take(floats, count)
    }

    private fun width(): Int =
        when (encoding) {
            AudioFormat.ENCODING_PCM_8BIT -> 1
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
            AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 4
            else -> 2
        }

    private fun next(bytes: ByteBuffer): Float =
        when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> bytes.getFloat()
            AudioFormat.ENCODING_PCM_32BIT -> bytes.getInt() / 2147483648f
            AudioFormat.ENCODING_PCM_8BIT -> ((bytes.get().toInt() and 0xFF) - 128) / 128f
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val low = bytes.get().toInt() and 0xFF
                val middle = bytes.get().toInt() and 0xFF
                (low or (middle shl 8) or (bytes.get().toInt() shl 16)) / 8388608f
            }
            else -> bytes.getShort() / 32768f
        }
}
