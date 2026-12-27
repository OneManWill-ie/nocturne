@file:Suppress("TooManyFunctions", "MagicNumber") // one block of figures each; units

package dev.nocturne.player.info

import androidx.compose.runtime.Composable
import dev.nocturne.dsp.analysis.Analysis
import dev.nocturne.dsp.analysis.Loudness
import dev.nocturne.dsp.analysis.Moment
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.kilohertz
import dev.nocturne.player.files.FileFacts
import dev.nocturne.player.info.InfoText.gain
import dev.nocturne.player.info.InfoText.level
import dev.nocturne.player.nowplaying.averageKbps
import dev.nocturne.player.nowplaying.codecName
import dev.nocturne.player.nowplaying.formatTime
import java.util.Locale

/** What the file is. */
@Composable
internal fun FileFigures(
    track: TrackEntity,
    done: AnalysisState.Done,
    file: FileFacts?,
) {
    val analysis = done.analysis
    val lossless = file?.resolution != null
    val codec = codecName(track.path, done.shape.mimeType, file)
    Field("Codec", "$codec, ${if (lossless) "lossless" else "lossy"}")
    Fields { share ->
        Field("Sample rate", kilohertz(analysis.sampleRate), share)
        Field("Nyquist", InfoText.pitch(analysis.sampleRate / 2.0), share, Explanations.NYQUIST)
        Field("Reaches", analysis.cutoffHz?.let(InfoText::pitch), share, Explanations.CUTOFF)
    }
    val length = (analysis.seconds * 1000).toLong()
    Fields { share ->
        Field("Bit depth", file?.resolution?.let { "${it.bits}-bit" }, share)
        Field("Decoded as", done.shape.decodedAs, share)
        Field("Bitrate", file?.let { averageKbps(it.audioBytes, length) }, share)
    }
    Fields { share ->
        Field("Duration", formatTime(length), share)
        Field("Size", InfoText.megabytes(track.sizeBytes), share)
        Field("Samples", String.format(Locale.getDefault(), "%,d", analysis.frames), share)
    }
}

@Composable
internal fun StereoFigures(analysis: Analysis) {
    val stereo = analysis.stereo
    Fields { share ->
        Field("Channels", InfoText.channels(analysis.channels), share)
        val alike = stereo?.let { String.format(Locale.getDefault(), "%.2f", it.correlation) }
        Field("Correlation", alike, share, Explanations.CORRELATION)
    }
    if (stereo == null) return
    Fields { share ->
        val louder = if (stereo.balanceDb >= 0) "L" else "R"
        Field("Balance", "$louder +" + level(kotlin.math.abs(stereo.balanceDb), "dB", 2), share)
        Field("Side / mid", level(stereo.sideToMidDb, "dB"), share, Explanations.SIDE_MID)
    }
}

@Composable
internal fun SilenceFigures(analysis: Analysis) {
    val silence = analysis.silence
    Fields { share ->
        Field("Leading silence", level(silence.leadingSeconds, "s", 2), share)
        Field("Trailing silence", level(silence.trailingSeconds, "s", 2), share)
    }
    val gaps =
        silence.gaps.take(MOST_GAPS).joinToString("\n") {
            level(it.seconds, "s") + " at " + InfoText.moment(it.atSeconds)
        }
    val more = silence.gaps.size - MOST_GAPS
    Field("Silent gaps within", gaps.ifEmpty { "None" } + if (more > 0) "\nand $more more" else "")
}

private const val MOST_GAPS = 5

@Composable
internal fun BandFigures(analysis: Analysis) {
    val bands = analysis.bands
    Fields { share ->
        Field("Bass", level(bands.bass, "dB"), share, Explanations.BANDS)
        Field("Mid", level(bands.mid, "dB"), share, Explanations.BANDS)
        Field("Treble", level(bands.treble, "dB"), share, Explanations.BANDS)
    }
    Field("Subsonic", level(bands.subsonic, "dB"), help = Explanations.SUBSONIC)
}

private fun timed(
    moment: Moment,
    unit: String,
    decimals: Int = 1,
): String = level(moment.db, unit, decimals) + "\nat " + InfoText.moment(moment.atSeconds)

@Composable
internal fun LevelFigures(analysis: Analysis) {
    Fields { share ->
        Field("Peak", timed(analysis.peak, "dBFS", 2), share, Explanations.PEAK)
        Field("True peak", timed(analysis.truePeak, "dBTP", 2), share, Explanations.TRUE_PEAK)
        Field("DC offset", level(analysis.dcOffsetPercent, "%", 4), share, Explanations.DC_OFFSET)
    }
    Fields { share ->
        Field("RMS", level(analysis.rmsDb, "dBFS"), share, Explanations.RMS)
        Field("Dynamic range", analysis.dynamicRange?.let { "DR$it" }, share, Explanations.DR)
    }
    val names = if (analysis.levels.size > 1) listOf("L", "R") else listOf("Mono")
    val channels =
        analysis.levels.zip(names).joinToString("\n") { (it, name) ->
            "$name: peak ${level(it.peakDb, "")}, RMS ${level(it.rmsDb, "dBFS")}\n" +
                "crest ${level(it.crestDb, "dB")}" + it.dynamicRange?.let { dr -> ", DR $dr" }.orEmpty()
        }
    Field("Per channel", channels, help = Explanations.PER_CHANNEL)
}

@Composable
internal fun LoudnessFigures(
    analysis: Analysis,
    taggedGain: Double?,
) {
    val loudness = analysis.loudness
    Fields { share ->
        val integrated = loudness?.let { level(it.integrated, "LUFS") }
        Field("Loudness", integrated, share, Explanations.LOUDNESS)
        Field("Range", loudness?.let { level(it.range, "LU") }, share, Explanations.RANGE)
        val peakToLoudness = loudness?.let { level(analysis.truePeak.db - it.integrated, "dB") }
        Field("PLR", peakToLoudness, share, Explanations.PLR)
    }
    Fields { share ->
        Field("Max momentary", loudness?.let { timed(it.maxMomentary, "LUFS") }, share, Explanations.MOMENTARY)
        Field("Max short-term", loudness?.maxShortTerm?.let { timed(it, "LUFS") }, share, Explanations.SHORT_TERM)
    }
    GainFigures(analysis, loudness, taggedGain)
}

/** What gain would do, and what the file's own tag does. */
@Composable
private fun GainFigures(
    analysis: Analysis,
    loudness: Loudness?,
    taggedGain: Double?,
) {
    val suggested = loudness?.let { REPLAYGAIN_LUFS - it.integrated }
    val peak = analysis.truePeak.db
    Fields { share ->
        Field("Suggested track gain", suggested?.let(::gain), share, Explanations.SUGGESTED)
        Field("Tagged track gain", taggedGain?.let(::gain), share)
    }
    Fields { share ->
        Field("Headroom", gain(CEILING_DBTP - peak), share, Explanations.HEADROOM)
        Field("True peak after suggested", suggested?.let { level(peak + it, "dBTP", 2) }, share)
        Field("True peak after tagged", taggedGain?.let { level(peak + it, "dBTP", 2) }, share)
    }
    val clipped = analysis.clippedRuns
    val places = if (clipped == 0) "None" else "$clipped ${if (clipped == 1) "place" else "places"}"
    Field("Clipping", places, help = Explanations.CLIPPING)
}

private const val REPLAYGAIN_LUFS = -18.0
private const val CEILING_DBTP = -1.0
