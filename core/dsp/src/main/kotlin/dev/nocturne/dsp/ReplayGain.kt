@file:Suppress("MatchingDeclarationName") // the settings and the gain they produce

package dev.nocturne.dsp

import kotlin.math.log10
import kotlin.math.pow

enum class ReplayGainMode { Off, Apply, ApplyPreventClip }

/** Auto uses album gain while a neighbour in the queue is from the same album. */
enum class ReplayGainSource { Track, Album, Auto }

data class ReplayGainSettings(
    val mode: ReplayGainMode = ReplayGainMode.ApplyPreventClip,
    val source: ReplayGainSource = ReplayGainSource.Auto,
    val preampDb: Float = 0f,
    /** Used instead of [preampDb] for files without loudness tags. */
    val untaggedPreampDb: Float = 0f,
)

/** A file's loudness tags: gains in ReplayGain dB, peaks as a fraction of full scale. */
data class LoudnessTags(
    val trackGain: Double? = null,
    val trackPeak: Double? = null,
    val albumGain: Double? = null,
    val albumPeak: Double? = null,
)

/**
 * The factor to multiply samples by (spec-replaygain §2). When clipping is to
 * be prevented, a file with no peak tag is assumed to reach full scale, so it
 * is turned down but never up.
 */
fun replayGain(
    tags: LoudnessTags,
    settings: ReplayGainSettings,
    sharesAlbum: Boolean,
): Float {
    if (settings.mode == ReplayGainMode.Off) return 1f
    val album =
        settings.source == ReplayGainSource.Album ||
            (settings.source == ReplayGainSource.Auto && sharesAlbum)
    val useAlbum = tags.albumGain != null && (album || tags.trackGain == null)
    val tagged = if (useAlbum) tags.albumGain else tags.trackGain
    val peak = if (useAlbum) tags.albumPeak ?: tags.trackPeak else tags.trackPeak
    val db = if (tagged == null) settings.untaggedPreampDb.toDouble() else tagged + settings.preampDb
    var gain = DB_BASE.pow(db / DB_PER_DECADE)
    if (settings.mode == ReplayGainMode.ApplyPreventClip) {
        val top = peak ?: 1.0
        if (top > 0.0 && gain * top > 1.0) gain = 1.0 / top
    }
    return gain.toFloat()
}

fun gainToDb(gain: Float): Double = DB_PER_DECADE * log10(gain.toDouble())

private const val DB_BASE = 10.0
private const val DB_PER_DECADE = 20.0
