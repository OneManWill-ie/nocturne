package dev.nocturne.library.tags

/** FLAC: "fLaC" magic + metadata blocks; type 4 is the Vorbis comment block. */
@Suppress("MagicNumber", "ReturnCount") // byte-level format code
object FlacParser {
    private const val MAGIC = "fLaC"
    private const val BLOCK_HEADER_SIZE = 4
    private const val VORBIS_COMMENT_TYPE = 4

    fun parse(src: TagSource): ParsedTags {
        if (src.length < BLOCK_HEADER_SIZE) return ParsedTags()
        val magic = src.read(0, 4)
        if (String(magic, Charsets.ISO_8859_1) != MAGIC) return ParsedTags()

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

            if (type == VORBIS_COMMENT_TYPE && size in 1..MAX_BLOCK) {
                val block = src.read(pos + BLOCK_HEADER_SIZE, size)
                return VorbisComments.parse(block)
            }
            if (isLast) break
            pos += BLOCK_HEADER_SIZE + size
        }
        return ParsedTags()
    }

    private const val MAX_BLOCK = 16 * 1024 * 1024
}
