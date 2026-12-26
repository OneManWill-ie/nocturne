@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.engine.standard

import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Util
import androidx.media3.decoder.CryptoConfig
import androidx.media3.decoder.DecoderException
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.decoder.SimpleDecoder
import androidx.media3.decoder.SimpleDecoderOutputBuffer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DecoderAudioRenderer
import dev.nocturne.dsp.AlacDecoder
import java.nio.ByteOrder

private const val BUFFERS = 4
private const val INPUT_SIZE = 64 * 1024
private const val TWENTY = 20

/** Apple Lossless, with our own decoder: most devices have none. */
internal open class AlacRenderer(
    handler: Handler,
    listener: AudioRendererEventListener,
    sink: AudioSink,
) : DecoderAudioRenderer<AlacStreamDecoder>(handler, listener, sink) {
    override fun getName(): String = "AlacRenderer"

    override fun supportsFormatInternal(format: Format): Int {
        val config = format.initializationData.firstOrNull()
        val decoder = config?.let { runCatching { AlacDecoder(it) }.getOrNull() }
        return when {
            format.sampleMimeType != MimeTypes.AUDIO_ALAC -> C.FORMAT_UNSUPPORTED_TYPE
            decoder == null -> C.FORMAT_UNSUPPORTED_SUBTYPE
            sinkSupportsFormat(outputFormat(decoder)) -> C.FORMAT_HANDLED
            else -> C.FORMAT_UNSUPPORTED_SUBTYPE
        }
    }

    override fun createDecoder(
        format: Format,
        cryptoConfig: CryptoConfig?,
    ): AlacStreamDecoder {
        val largest = format.maxInputSize.takeIf { it != Format.NO_VALUE } ?: INPUT_SIZE
        return AlacStreamDecoder(AlacDecoder(format.initializationData.first()), largest)
    }

    override fun getOutputFormat(decoder: AlacStreamDecoder): Format = outputFormat(decoder.alac)

    private fun outputFormat(decoder: AlacDecoder): Format {
        val encoding =
            when (decoder.bitDepth) {
                TWENTY -> C.ENCODING_PCM_24BIT
                else -> Util.getPcmEncoding(decoder.bitDepth)
            }
        return Util.getPcmFormat(encoding, decoder.channels, decoder.sampleRate)
    }
}

/** Runs [alac] on Media3's decoding thread. */
@Suppress("UNCHECKED_CAST")
internal class AlacStreamDecoder(
    val alac: AlacDecoder,
    inputSize: Int,
) : SimpleDecoder<DecoderInputBuffer, SimpleDecoderOutputBuffer, DecoderException>(
        // Media3 wants them empty, and fills them itself.
        arrayOfNulls<DecoderInputBuffer>(BUFFERS) as Array<DecoderInputBuffer>,
        arrayOfNulls<SimpleDecoderOutputBuffer>(BUFFERS) as Array<SimpleDecoderOutputBuffer>,
    ) {
    private var packet = ByteArray(inputSize)

    init {
        setInitialInputBufferSize(inputSize)
    }

    override fun getName(): String = "nocturne-alac"

    override fun createInputBuffer(): DecoderInputBuffer {
        return DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT)
    }

    override fun createOutputBuffer(): SimpleDecoderOutputBuffer = SimpleDecoderOutputBuffer(::releaseOutputBuffer)

    override fun createUnexpectedDecodeException(error: Throwable): DecoderException {
        return DecoderException("ALAC decoding failed", error)
    }

    override fun decode(
        inputBuffer: DecoderInputBuffer,
        outputBuffer: SimpleDecoderOutputBuffer,
        reset: Boolean,
    ): DecoderException? {
        val data = inputBuffer.data ?: return DecoderException("Empty ALAC packet")
        val size = data.limit()
        if (size > packet.size) packet = ByteArray(size)
        data.position(0)
        data.get(packet, 0, size)
        val out = outputBuffer.init(inputBuffer.timeUs, alac.maxOutputBytes)
        out.order(ByteOrder.nativeOrder())
        return try {
            // Every packet stands alone, so a seek needs nothing from here.
            out.limit(alac.decode(packet, size, out))
            out.position(0)
            null
        } catch (damaged: IllegalArgumentException) {
            DecoderException("Damaged ALAC packet", damaged)
        }
    }
}
