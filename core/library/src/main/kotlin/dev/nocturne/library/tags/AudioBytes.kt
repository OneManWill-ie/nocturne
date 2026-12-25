@file:Suppress("MagicNumber", "ReturnCount", "LoopWithTooManyJumpStatements") // byte-level format code

package dev.nocturne.library.tags

/**
 * How much of a file is sound rather than the tags and cover art carried with
 * it, so that a bitrate worked out from it isn't flattered by a large picture.
 */
object AudioBytes {
    private const val ID3_HEADER = 10
    private const val OGG_HEADER = 27
    private const val MP4_HEADER = 8
    private const val MOST_PAGES = 4096

    fun of(src: TagSource): Long {
        if (src.length < 12L) return src.length
        val head = src.read(0, 12)
        val magic = String(head, 0, 4, Charsets.ISO_8859_1)
        val sound =
            when {
                magic.startsWith("ID3") -> afterId3(src, head)
                magic == "fLaC" -> src.length - flacFrames(src, 0L)
                magic == "OggS" -> oggSound(src)
                String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> mediaData(src)
                else -> src.length
            }
        return if (sound > 0) sound else src.length
    }

    private fun afterId3(
        src: TagSource,
        head: ByteArray,
    ): Long {
        val size = (6 until ID3_HEADER).fold(0L) { all, at -> (all shl 7) or (head[at].toLong() and 0x7F) }
        val end = ID3_HEADER + size
        val flac = end + 4 <= src.length && String(src.read(end, 4), Charsets.ISO_8859_1) == "fLaC"
        return src.length - if (flac) flacFrames(src, end) else end
    }

    /** Where the frames begin, past every metadata block. */
    private fun flacFrames(
        src: TagSource,
        start: Long,
    ): Long {
        var at = start + 4
        while (at + 4 <= src.length) {
            val header = src.read(at, 4)
            at += 4 + Chunked.be(header, 1, 3)
            if (header[0].toInt() and 0x80 != 0) break
        }
        return at
    }

    /** From the first page that ends some audio; the ones before hold the tags. */
    private fun oggSound(src: TagSource): Long {
        var at = 0L
        repeat(MOST_PAGES) {
            if (at + OGG_HEADER > src.length) return 0
            val header = src.read(at, OGG_HEADER)
            if (String(header, 0, 4, Charsets.ISO_8859_1) != "OggS") return 0
            if (Chunked.le(header, 6, 8) > 0) return src.length - at
            val segments = header[26].toInt() and 0xFF
            val body = src.read(at + OGG_HEADER, segments).sumOf { it.toInt() and 0xFF }
            at += OGG_HEADER + segments + body
        }
        return 0
    }

    /** The `mdat` boxes of an MP4. */
    private fun mediaData(src: TagSource): Long {
        var at = 0L
        var found = 0L
        while (at + MP4_HEADER <= src.length) {
            val header = src.read(at, MP4_HEADER)
            var size = Chunked.be(header, 0, 4)
            var headed = MP4_HEADER.toLong()
            if (size == 1L && at + 2 * MP4_HEADER <= src.length) {
                size = Chunked.be(src.read(at + MP4_HEADER, MP4_HEADER), 0, 8)
                headed = 2L * MP4_HEADER
            } else if (size == 0L) {
                size = src.length - at
            }
            if (size < headed || size > src.length - at) break
            if (String(header, 4, 4, Charsets.ISO_8859_1) == "mdat") found += size - headed
            at += size
        }
        return found
    }
}
