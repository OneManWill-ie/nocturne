@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.engine.standard

import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import dev.nocturne.playback.log.EventLog
import java.io.IOException

/** What only the engine knows: files being read, and trouble getting sound out. */
internal class EngineLog : AnalyticsListener {
    override fun onLoadStarted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
    ) = EventLog.note("Reading ${loadEventInfo.uri.lastPathSegment}")

    override fun onLoadCompleted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
    ) = EventLog.note("Read ${loadEventInfo.uri.lastPathSegment}")

    override fun onLoadError(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
        error: IOException,
        wasCanceled: Boolean,
    ) = EventLog.warn("Couldn't read ${loadEventInfo.uri.lastPathSegment}", error)

    override fun onAudioUnderrun(
        eventTime: AnalyticsListener.EventTime,
        bufferSize: Int,
        bufferSizeMs: Long,
        elapsedSinceLastFeedMs: Long,
    ) = EventLog.warn("Sound ran dry, $elapsedSinceLastFeedMs ms since it was last fed")

    override fun onAudioSinkError(
        eventTime: AnalyticsListener.EventTime,
        audioSinkError: Exception,
    ) = EventLog.warn("Sound output error", audioSinkError)

    override fun onAudioCodecError(
        eventTime: AnalyticsListener.EventTime,
        audioCodecError: Exception,
    ) = EventLog.warn("Decoder error", audioCodecError)
}
