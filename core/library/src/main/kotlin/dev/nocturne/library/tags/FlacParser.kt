package dev.nocturne.library.tags

import java.math.BigDecimal

private const val KILO_DIGITS = 3

/** How finely a lossless file is sampled. */
data class Resolution(
    val bits: Int,
    val sampleRate: Int,
) {
    /** "24-bit / 96 kHz". */
    val label: String get() = "$bits-bit / ${kilohertz(sampleRate)}"
}

/** "44.1 kHz". */
fun kilohertz(sampleRate: Int): String {
    val number = BigDecimal(sampleRate).movePointLeft(KILO_DIGITS).stripTrailingZeros()
    return number.toPlainString() + " kHz"
}

/** FLAC: "fLaC" magic + metadata blocks; type 4 is the Vorbis comment block. */
@Suppress("MagicNumber", "ReturnCount") // byte-level format code
object FlacParser {
    private const val MAGIC = "fLaC"
    private const val BLOCK_HEADER_SIZE = 4
    private const val VORBIS_COMMENT_TYPE = 4
    private const val STREAM_INFO_TYPE = 0
    private const val STREAM_INFO_SIZE = 34

    fun parse(src: TagSource): ParsedTags = commentBlock(src)?.let { VorbisComments.parse(it) } ?: ParsedTags()

    /** From the stream's own header, which every FLAC file starts with. */
    fun resolution(src: TagSource): Resolution? {
        val info = block(src, STREAM_INFO_TYPE)?.takeIf { it.size >= STREAM_INFO_SIZE } ?: return null

        // Twenty bits of rate, three of channels, then five of depth less one.
        fun at(index: Int) = info[index].toInt() and 0xFF
        val rate = (at(10) shl 12) or (at(11) shl 4) or (at(12) shr 4)
        val bits = (((at(12) and 1) shl 4) or (at(13) shr 4)) + 1
        return Resolution(bits, rate).takeIf { rate > 0 }
    }

    /** The body of the Vorbis comment block, if the file has one. */
    internal fun commentBlock(src: TagSource): ByteArray? = block(src, VORBIS_COMMENT_TYPE)

    private fun block(
        src: TagSource,
        wanted: Int,
    ): ByteArray? {
        if (src.length < BLOCK_HEADER_SIZE) return null
        val magic = src.read(0, 4)
        if (String(magic, Charsets.ISO_8859_1) != MAGIC) return null

        var pos = 4L
        while (pos + BLOCK_HEADER_SIZE <= src.length) {
            val header = src.read(pos, 1)
            val isLast = header[0].toInt() and 0x80 != 0
            val type = header[0].toInt() and 0x7F
            val sizeBytes = src.read(pos + 1, 3)
            val size =
                ((sizeBytes[0].toInt() and 0xFF) shl 16) or
                    ((sizeBytes[1].toInt() and 0xFF) shl 8) or
                    (sizeBytes[2].toInt() and 0xFF)

            if (type == wanted && size in 1..MAX_BLOCK) return src.read(pos + BLOCK_HEADER_SIZE, size)
            if (isLast) break
            pos += BLOCK_HEADER_SIZE + size
        }
        return null
    }

    private const val MAX_BLOCK = 16 * 1024 * 1024
}
