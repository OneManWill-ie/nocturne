@file:Suppress("LongParameterList") // flat results

package dev.nocturne.dsp.analysis

/** A level with the moment it was reached. */
data class Moment(
    val db: Double,
    val atSeconds: Double,
)

data class ChannelLevels(
    val peakDb: Double,
    val rmsDb: Double,
    /** Null for a channel too quiet to say anything about. */
    val dynamicRange: Int?,
) {
    val crestDb: Double get() = peakDb - rmsDb
}

/** Loudness as EBU R128 measures it, in LUFS; the range in LU. */
data class Loudness(
    val integrated: Double,
    val range: Double,
    val maxMomentary: Moment,
    /** Null for anything shorter than the three seconds it takes. */
    val maxShortTerm: Moment?,
)

/** A stretch of silence within the music. */
data class Gap(
    val atSeconds: Double,
    val seconds: Double,
)

data class Silence(
    val leadingSeconds: Double,
    val trailingSeconds: Double,
    val gaps: List<Gap>,
)

data class Stereo(
    /** 1 for the same sound both sides, 0 for unrelated, -1 for opposite. */
    val correlation: Double,
    /** Positive when the left is louder. */
    val balanceDb: Double,
    val sideToMidDb: Double,
)

/** Each band's share of the whole signal's energy, in dB (0 would be all of it). */
data class Bands(
    val subsonic: Double,
    val bass: Double,
    val mid: Double,
    val treble: Double,
)

/** Level by time and pitch: [columns] × [rows] of dBFS, low pitch first, for each view. */
class Spectrogram(
    val columns: Int,
    val rows: Int,
    val secondsPerColumn: Double,
    val lowestHz: Double,
    val highestHz: Double,
    val both: FloatArray,
    val left: FloatArray,
    /** Null for mono. */
    val right: FloatArray?,
)

data class Analysis(
    val sampleRate: Int,
    val channels: Int,
    val frames: Long,
    val levels: List<ChannelLevels>,
    val peak: Moment,
    val truePeak: Moment,
    val dcOffsetPercent: Double,
    val rmsDb: Double,
    val dynamicRange: Int?,
    /** Null for silence, or anything under half a second. */
    val loudness: Loudness?,
    val silence: Silence,
    val stereo: Stereo?,
    val bands: Bands,
    /** The highest pitch with anything in it; null if there is nothing at all. */
    val cutoffHz: Double?,
    /** Places where the signal sits at full scale for three samples or more. */
    val clippedRuns: Int,
    val spectrogram: Spectrogram,
) {
    val seconds: Double get() = frames.toDouble() / sampleRate
}
