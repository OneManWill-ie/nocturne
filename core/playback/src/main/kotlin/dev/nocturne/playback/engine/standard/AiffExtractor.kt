@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@file:Suppress("MagicNumber", "ReturnCount", "TooManyFunctions") // byte-level format code

package dev.nocturne.playback.engine.standard

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.Util
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.TrackOutput
import dev.nocturne.dsp.swapSamples
import dev.nocturne.library.tags.AiffFormat

private const val FRAMES_PER_READ = 2048
private const val CHUNK_HEADER = 8
private const val MICROS = 1_000_000L

/**
 * AIFF and uncompressed AIFC, which Media3 can't open: the samples are plain
 * PCM, mostly big-endian, and are handed on little-endian.
 */
internal class AiffExtractor : Extractor {
    private lateinit var output: ExtractorOutput
    private lateinit var track: TrackOutput
    private val scratch = ByteArray(CHUNK_HEADER)

    private var format: AiffFormat? = null
    private var dataStart = -1L
    private var dataSize = 0L
    private var parsed = false
    private var frame = 0L

    /** Set when the samples come before the format, which is then found first. */
    private var pastData = false

    override fun sniff(input: ExtractorInput): Boolean {
        val head = ByteArray(12)
        if (!input.peekFully(head, 0, 12, true)) return false
        val kind = String(head, 8, 4, Charsets.ISO_8859_1)
        return String(head, 0, 4, Charsets.ISO_8859_1) == "FORM" && (kind == "AIFF" || kind == "AIFC")
    }

    override fun init(output: ExtractorOutput) {
        this.output = output
        track = output.track(0, C.TRACK_TYPE_AUDIO)
        output.endTracks()
    }

    override fun read(
        input: ExtractorInput,
        seekPosition: PositionHolder,
    ): Int = if (parsed) readSamples(input, seekPosition) else readHeader(input, seekPosition)

    override fun seek(
        position: Long,
        timeUs: Long,
    ) {
        val format = format
        frame = if (format == null || !parsed) 0 else (position - dataStart).coerceAtLeast(0) / frameSize(format)
    }

    override fun release() = Unit

    /** One chunk at a time, until both the format and the samples have been found. */
    private fun readHeader(
        input: ExtractorInput,
        seekPosition: PositionHolder,
    ): Int {
        if (input.position == 0L) input.skipFully(12)
        if (!input.readFully(scratch, 0, CHUNK_HEADER, true)) return Extractor.RESULT_END_OF_INPUT
        val id = String(scratch, 0, 4, Charsets.ISO_8859_1)
        val size = (4..7).fold(0L) { total, i -> (total shl 8) or (scratch[i].toLong() and 0xFF) }
        val next = input.position + size + (size and 1)
        when (id) {
            "COMM" -> {
                val chunk = ByteArray(minOf(size, 64L).toInt())
                input.readFully(chunk, 0, chunk.size)
                format = AiffFormat.parse(chunk)
            }
            "SSND" -> {
                val lead = ByteArray(CHUNK_HEADER)
                input.readFully(lead, 0, CHUNK_HEADER)
                val offset = (0..3).fold(0L) { total, i -> (total shl 8) or (lead[i].toLong() and 0xFF) }
                dataStart = input.position + offset
                dataSize = size - CHUNK_HEADER - offset
                pastData = format == null
            }
        }
        val found = format
        if (found != null && dataStart >= 0) {
            start(found, input.length)
            seekPosition.position = dataStart
        } else {
            seekPosition.position = next
        }
        return Extractor.RESULT_SEEK
    }

    private fun start(
        format: AiffFormat,
        fileLength: Long,
    ) {
        val encoding = encoding(format) ?: throw ParserException.createForUnsupportedContainerFeature("AIFF coding")
        if (fileLength != C.LENGTH_UNSET.toLong()) dataSize = minOf(dataSize, fileLength - dataStart)
        val frames = dataSize / frameSize(format)
        track.format(
            Format.Builder()
                .setSampleMimeType(MimeTypes.AUDIO_RAW)
                .setChannelCount(format.channels)
                .setSampleRate(format.sampleRate)
                .setPcmEncoding(encoding)
                .setMaxInputSize(FRAMES_PER_READ * frameSize(format))
                .build(),
        )
        output.seekMap(Seeker(dataStart, frames, frameSize(format), format.sampleRate))
        parsed = true
        frame = 0
    }

    private fun readSamples(
        input: ExtractorInput,
        seekPosition: PositionHolder,
    ): Int {
        val format = format ?: return Extractor.RESULT_END_OF_INPUT
        val size = frameSize(format)
        val at = dataStart + frame * size
        if (input.position != at) {
            seekPosition.position = at
            return Extractor.RESULT_SEEK
        }
        val left = dataSize / size - frame
        if (left <= 0) return Extractor.RESULT_END_OF_INPUT
        val frames = minOf(left, FRAMES_PER_READ.toLong()).toInt()
        val bytes = ByteArray(frames * size)
        if (!input.readFully(bytes, 0, bytes.size, true)) return Extractor.RESULT_END_OF_INPUT
        toNative(bytes, format)
        track.sampleData(ParsableByteArray(bytes), bytes.size)
        track.sampleMetadata(frame * MICROS / format.sampleRate, C.BUFFER_FLAG_KEY_FRAME, bytes.size, 0, null)
        frame += frames
        return Extractor.RESULT_CONTINUE
    }

    private fun toNative(
        bytes: ByteArray,
        format: AiffFormat,
    ) {
        if (format.compression == "sowt") return
        val width = sampleWidth(format)
        // Eight-bit AIFF is signed, where Android's eight-bit is not.
        if (width == 1) {
            for (i in bytes.indices) bytes[i] = (bytes[i].toInt() xor 0x80).toByte()
        } else {
            swapSamples(bytes, bytes.size, width)
        }
    }

    private fun sampleWidth(format: AiffFormat): Int = (format.bits + 7) / 8

    private fun frameSize(format: AiffFormat): Int = sampleWidth(format) * format.channels

    private fun encoding(format: AiffFormat): Int? =
        when (format.compression) {
            "NONE", "sowt", "twos" -> Util.getPcmEncoding(sampleWidth(format) * 8).takeIf { it != C.ENCODING_INVALID }
            "fl32", "FL32" -> C.ENCODING_PCM_FLOAT
            else -> null
        }

    /** Every frame is the same size, so any moment's place is simple arithmetic. */
    private class Seeker(
        private val start: Long,
        private val frames: Long,
        private val frameSize: Int,
        private val rate: Int,
    ) : SeekMap {
        override fun isSeekable(): Boolean = true

        override fun getDurationUs(): Long = frames * MICROS / rate

        override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
            val frame = (timeUs * rate / MICROS).coerceIn(0, maxOf(frames - 1, 0))
            return SeekMap.SeekPoints(SeekPoint(frame * MICROS / rate, start + frame * frameSize))
        }
    }
}
