@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.engine.standard

import android.content.Context
import android.media.AudioFormat
import android.media.MediaFormat
import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import dev.nocturne.library.tags.FileTagSource
import dev.nocturne.library.tags.OggLength
import dev.nocturne.playback.engine.LoudnessBook
import dev.nocturne.playback.exceeds16Bits
import java.nio.file.Paths
import java.util.ArrayList

/** The standard renderers, with ReplayGain and Ogg end trimming applied to the audio one. */
internal class GainRenderersFactory(
    context: Context,
    private val book: LoudnessBook,
) : DefaultRenderersFactory(context) {
    private val streams = LoudnessStreams()

    /** The renderer's own timeline is protected, so it is read from inside a subclass. */
    private fun alacRenderer(
        handler: Handler,
        listener: AudioRendererEventListener,
        sink: AudioSink,
    ) = object : AlacRenderer(handler, listener, sink) {
        override fun onStreamChanged(
            formats: Array<out Format>,
            startPositionUs: Long,
            offsetUs: Long,
            mediaPeriodId: MediaSource.MediaPeriodId,
        ) {
            super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
            noteStream(timeline, mediaPeriodId, offsetUs)
        }
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink? =
        super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)
            ?.let { GainSink(it, streams, book) }

    @Suppress("LongParameterList") // Media3's signature
    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        // Ours goes first: the same Apple Lossless decoder on every device.
        out.add(alacRenderer(eventHandler, eventListener, audioSink))
        out.add(
            GainRenderer(context, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, audioSink),
        )
    }

    /** Notes where each track starts, which is all the sink can't tell for itself. */
    private fun noteStream(
        timeline: Timeline,
        periodId: MediaSource.MediaPeriodId,
        offsetUs: Long,
    ) {
        streams.add(describe(timeline, periodId.periodUid, offsetUs))
    }

    private fun describe(
        timeline: Timeline,
        periodUid: Any,
        offsetUs: Long,
    ): LoudnessStream {
        if (timeline.getIndexOfPeriod(periodUid) == C.INDEX_UNSET) return LoudnessStream(offsetUs, null, null, null)
        val index = timeline.getPeriodByUid(periodUid, Timeline.Period()).windowIndex

        val window = Timeline.Window()

        fun item(at: Int): MediaItem? {
            return if (at in 0 until timeline.windowCount) timeline.getWindow(at, window).mediaItem else null
        }

        val path = item(index)?.localConfiguration?.uri?.path
        return LoudnessStream(
            offsetUs,
            item(index)?.mediaId,
            item(index - 1)?.mediaId,
            item(index + 1)?.mediaId,
            path?.let(::oggLength),
        )
    }

    /** Reads the file's last page: a few milliseconds, well before the track is heard. */
    private fun oggLength(path: String): OggLength? {
        return runCatching { FileTagSource(Paths.get(path)).use(OggLength::read) }.getOrNull()
    }

    /** The platform's decoders, reporting each new track. */
    @Suppress("LongParameterList") // Media3's constructor
    private inner class GainRenderer(
        context: Context,
        selector: MediaCodecSelector,
        fallback: Boolean,
        handler: Handler,
        listener: AudioRendererEventListener,
        sink: AudioSink,
    ) : MediaCodecAudioRenderer(context, selector, fallback, handler, listener, sink) {
        /** Media3 asks every decoder for float once it may; only some sources have the depth for it. */
        override fun getMediaFormat(
            format: Format,
            codecMimeType: String,
            codecMaxInputSize: Int,
            codecOperatingRate: Float,
        ): MediaFormat =
            super.getMediaFormat(format, codecMimeType, codecMaxInputSize, codecOperatingRate).also {
                val asked = it.containsKey(MediaFormat.KEY_PCM_ENCODING)
                if (asked && !exceeds16Bits(format.sampleMimeType, format.pcmEncoding, format.initializationData)) {
                    it.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                }
            }

        override fun onStreamChanged(
            formats: Array<out Format>,
            startPositionUs: Long,
            offsetUs: Long,
            mediaPeriodId: MediaSource.MediaPeriodId,
        ) {
            super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
            noteStream(timeline, mediaPeriodId, offsetUs)
        }
    }
}
