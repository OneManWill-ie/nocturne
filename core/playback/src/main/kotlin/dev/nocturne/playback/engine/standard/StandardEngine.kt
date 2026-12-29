@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.engine.standard

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ExtractorsFactory
import dev.nocturne.playback.PlaybackStore
import dev.nocturne.playback.engine.LoudnessBook
import dev.nocturne.playback.engine.PlayerEngine

private const val WIND_MS = 10_000L

/** How much of the next song is read before it is its turn. */
private const val PRELOAD_NEXT_US = 10_000_000L

/** Media3's ExoPlayer, with our gain and trimming, and our readers for what it lacks. */
internal class StandardEngine(
    context: Context,
    loudness: LoudnessBook,
) : PlayerEngine {
    private val choices = PlaybackStore(context).load()

    // Float output is what carries more than 16 bits through; see [exceeds16Bits].
    private val renderers =
        GainRenderersFactory(context, loudness)
            .setEnableAudioFloatOutput(choices.fullDepth)

    private val exo =
        ExoPlayer.Builder(context, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context, extractors()))
            // true = ExoPlayer manages audio focus for us
            .setAudioAttributes(musicAttributes(), true)
            .setHandleAudioBecomingNoisy(true)
            // With the screen off the processor may sleep between songs, and the next never start.
            .setWakeMode(C.WAKE_MODE_LOCAL)
            // A car's or headset's wind buttons move ten seconds either way.
            .setSeekBackIncrementMs(WIND_MS)
            .setSeekForwardIncrementMs(WIND_MS)
            .build()
            .also {
                // Opening the next song ahead makes a skip to it a little quicker, but the
                // player can then stick at the start of a song; off unless asked for.
                if (choices.opensNext) {
                    it.preloadConfiguration = ExoPlayer.PreloadConfiguration(PRELOAD_NEXT_US)
                }
                it.addAnalyticsListener(EngineLog())
            }

    override val player: Player get() = exo

    override var pausesAtEndOfSong: Boolean
        get() = exo.pauseAtEndOfMediaItems
        set(value) {
            exo.pauseAtEndOfMediaItems = value
        }
}

private fun musicAttributes(): AudioAttributes =
    AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

/** Media3's readers, and ours for AIFF. */
private fun extractors(): ExtractorsFactory =
    ExtractorsFactory {
        val usual = DefaultExtractorsFactory().createExtractors()
        Array(usual.size + 1) { if (it == 0) AiffExtractor() else usual[it - 1] }
    }
