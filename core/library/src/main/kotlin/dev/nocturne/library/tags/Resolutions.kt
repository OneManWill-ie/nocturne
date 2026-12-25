@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

import java.nio.ByteBuffer

/** An AIFF `COMM` chunk: how the samples that follow are laid out. */
data class AiffFormat(
    val channels: Int,
    val frames: Long,
    val bits: Int,
    val sampleRate: Int,
    /** "NONE" for plain AIFF; AIFC may say "sowt" (little-endian) or "fl32". */
    val compression: String,
) {
    companion object {
        private const val PLAIN = 18

        fun parse(chunk: ByteArray): AiffFormat? {
            if (chunk.size < PLAIN) return null
            val bytes = ByteBuffer.wrap(chunk)
            val channels = bytes.getShort(0).toInt()
            val frames = bytes.getInt(2).toLong() and 0xFFFFFFFFL
            val bits = bytes.getShort(6).toInt()
            // An 80-bit float: exponent, then the whole part and fraction in 64 bits.
            val shift = 16383 + 63 - (bytes.getShort(8).toInt() and 0x7FFF)
            val rate = if (shift in 0..63) (bytes.getLong(10) ushr shift).toInt() else 0
            val compression = if (chunk.size >= PLAIN + 4) String(chunk, PLAIN, 4, Charsets.ISO_8859_1) else "NONE"
            return AiffFormat(channels, frames, bits, rate, compression).takeIf { channels > 0 && rate > 0 }
        }
    }
}

/** How finely a lossless file is sampled: FLAC, WAV, AIFF and Apple Lossless. Null for anything lossy. */
object Resolutions {
    private const val PCM = 1
    private const val FLOAT = 3
    private const val EXTENSIBLE = 0xFFFE

    fun of(src: TagSource): Resolution? {
        if (src.length < 12L) return null
        return when {
            Chunked.isWav(src) -> wav(src)
            Chunked.isAiff(src) -> aiff(src)
            String(src.read(4, 4), Charsets.ISO_8859_1) == "ftyp" -> alac(src)
            String(src.read(0, 4), Charsets.ISO_8859_1) == "OggS" -> oggFlac(src)
            else -> FlacParser.resolution(TagParser.tagsIn(src))
        }
    }

    private fun wav(src: TagSource): Resolution? {
        val chunk = Chunked.chunks(src).firstOrNull { it.id == "fmt " && it.size >= 16 } ?: return null
        val fmt = src.read(chunk.at, 16)
        val coding = Chunked.le(fmt, 0, 2).toInt()
        if (coding != PCM && coding != FLOAT && coding != EXTENSIBLE) return null
        return Resolution(Chunked.le(fmt, 14, 2).toInt(), Chunked.le(fmt, 4, 4).toInt())
    }

    private fun aiff(src: TagSource): Resolution? {
        val chunk = Chunked.chunks(src).firstOrNull { it.id == "COMM" } ?: return null
        val format = AiffFormat.parse(src.read(chunk.at, minOf(chunk.size, 64L).toInt())) ?: return null
        return Resolution(format.bits, format.sampleRate)
    }

    private fun oggFlac(src: TagSource): Resolution? {
        val fields = OggFlac.streamInfo(src) ?: return null
        val bits = ((fields ushr 36) and 0x1F).toInt() + 1
        return Resolution(bits, (fields ushr 44).toInt()).takeIf { it.sampleRate > 0 }
    }

    /** From the decoder configuration Apple Lossless keeps in the sample description. */
    private fun alac(src: TagSource): Resolution? {
        val config = Mp4Parser.alacConfig(src) ?: return null
        val rate = Chunked.be(config, 20, 4).toInt()
        return Resolution(config[5].toInt(), rate).takeIf { rate > 0 }
    }
}
