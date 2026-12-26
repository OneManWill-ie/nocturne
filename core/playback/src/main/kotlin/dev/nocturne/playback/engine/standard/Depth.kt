@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.engine.standard

import androidx.media3.common.C
import androidx.media3.common.MimeTypes

private const val USUAL_BITS = 16

/** Where "fLaC", a block header and the first ten bytes of STREAMINFO end. */
private const val PACKED_AT = 18
private const val BITS_SHIFT = 36
private const val BITS_MASK = 31L
private const val BYTE = 0xFFL

/**
 * Whether a source has more to it than 16 bits can carry, so that it is worth
 * asking its decoder for float. Everything else stays 16-bit: Media3 trims a
 * lossy file's padding only on that route, and changing the output's format
 * between two songs can leave a gap.
 *
 * [setup] is the format's initialisation data: for FLAC, its STREAMINFO.
 */
internal fun exceeds16Bits(
    mimeType: String?,
    pcmEncoding: Int,
    setup: List<ByteArray>,
): Boolean =
    when (mimeType) {
        MimeTypes.AUDIO_RAW ->
            pcmEncoding == C.ENCODING_PCM_24BIT ||
                pcmEncoding == C.ENCODING_PCM_32BIT ||
                pcmEncoding == C.ENCODING_PCM_FLOAT
        MimeTypes.AUDIO_FLAC -> (setup.firstOrNull()?.let(::flacBits) ?: USUAL_BITS) > USUAL_BITS
        else -> false
    }

/** Bits a sample, or null when [info] is too short to say. */
private fun flacBits(info: ByteArray): Int? {
    if (info.size < PACKED_AT + Long.SIZE_BYTES) return null
    var packed = 0L
    for (at in PACKED_AT until PACKED_AT + Long.SIZE_BYTES) {
        packed = (packed shl Byte.SIZE_BITS) or (info[at].toLong() and BYTE)
    }
    return ((packed shr BITS_SHIFT) and BITS_MASK).toInt() + 1
}
