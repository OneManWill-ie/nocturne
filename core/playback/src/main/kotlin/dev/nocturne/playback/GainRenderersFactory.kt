@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback

import android.content.Context
import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import java.util.ArrayList

/** The standard renderers, with ReplayGain applied to the audio one. */
internal class GainRenderersFactory(
    context: Context,
    private val book: LoudnessBook,
) : DefaultRenderersFactory(context) {
    private val streams = LoudnessStreams()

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
        out.add(
            GainRenderer(context, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, audioSink),
        )
    }

    /** Notes where each track starts, which is all the sink can't tell for itself. */
    @Suppress("LongParameterList") // Media3's constructor
    private inner class GainRenderer(
        context: Context,
        selector: MediaCodecSelector,
        fallback: Boolean,
        handler: Handler,
        listener: AudioRendererEventListener,
        sink: AudioSink,
    ) : MediaCodecAudioRenderer(context, selector, fallback, handler, listener, sink) {
        override fun onStreamChanged(
            formats: Array<out Format>,
            startPositionUs: Long,
            offsetUs: Long,
            mediaPeriodId: MediaSource.MediaPeriodId,
        ) {
            super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
            streams.add(describe(timeline, mediaPeriodId.periodUid, offsetUs))
        }

        private fun describe(
            timeline: Timeline,
            periodUid: Any,
            offsetUs: Long,
        ): LoudnessStream {
            if (timeline.getIndexOfPeriod(periodUid) == C.INDEX_UNSET) return LoudnessStream(offsetUs, null, null, null)
            val index = timeline.getPeriodByUid(periodUid, Timeline.Period()).windowIndex

            fun id(at: Int) =
                if (at in 0 until timeline.windowCount) {
                    timeline.getWindow(at, Timeline.Window()).mediaItem.mediaId
                } else {
                    null
                }

            return LoudnessStream(offsetUs, id(index), id(index - 1), id(index + 1))
        }
    }
}
