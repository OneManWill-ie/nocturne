package dev.nocturne.playback.engine.standard

import dev.nocturne.library.tags.OggLength
import kotlin.math.roundToLong

/**
 * How many of a decoded block's [frames] are real audio. [sinceStartUs] is the
 * block's timestamp counted from the start of its track.
 */
internal fun framesToKeep(
    length: OggLength,
    sinceStartUs: Long,
    frames: Int,
    sampleRate: Int,
): Int {
    val stamped = (sinceStartUs * sampleRate / MICROS_PER_SECOND).roundToLong()
    // Every block but the first is stamped as if the decoder had discarded nothing.
    val position = if (stamped <= 0) 0 else stamped - length.preSkip
    val left = length.frames - position
    // A second or more past the end means the file's own figure is wrong: play on.
    return if (left <= -sampleRate) frames else left.coerceIn(0, frames.toLong()).toInt()
}

private const val MICROS_PER_SECOND = 1_000_000.0
