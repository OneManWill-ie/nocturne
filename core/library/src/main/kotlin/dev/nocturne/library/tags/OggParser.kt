package dev.nocturne.library.tags

/**
 * Ogg (Vorbis/Opus): walks "OggS" pages, reassembles packets from the
 * lacing values, and parses the comment-header packet ("\u0003vorbis" or
 * "OpusTags"). CRCs are not validated (tolerant read of real-world files).
 */
@Suppress(
    "MagicNumber",
    "TooManyFunctions",
    "ReturnCount",
    "CyclomaticComplexMethod",
    "NestedBlockDepth",
    "LoopWithTooManyJumpStatements",
) // byte-level format code
object OggParser {
    private const val PAGE_MAGIC = "OggS"
    private const val PAGE_HEADER_SIZE = 27
    private const val SEGMENT_TERMINATOR = 255
    private const val VORBIS_COMMENT_PREFIX = 7 // 0x03 "vorbis"
    private const val OPUS_TAGS_PREFIX = 8 // "OpusTags"

    fun parse(src: TagSource): ParsedTags {
        if (src.length < PAGE_HEADER_SIZE) return ParsedTags()
        val magic = src.read(0, 4)
        if (String(magic, Charsets.ISO_8859_1) != PAGE_MAGIC) return ParsedTags()

        var pos = 0L
        var packet = ArrayList<Byte>(256)
        while (pos + PAGE_HEADER_SIZE <= src.length) {
            val header = src.read(pos, PAGE_HEADER_SIZE)
            if (String(header, 0, 4, Charsets.ISO_8859_1) != PAGE_MAGIC) break
            if (header[4].toInt() != 0) break // unknown Ogg version
            val segCount = header[26].toInt() and 0xFF
            if (segCount == 0) break
            val lacing = src.read(pos + PAGE_HEADER_SIZE, segCount)
            val payloadLen = lacing.sumOf { it.toInt() and 0xFF }
            if (payloadLen <= 0 || pos + PAGE_HEADER_SIZE + segCount + payloadLen > src.length) break

            var payloadPos = pos + PAGE_HEADER_SIZE + segCount
            val payload = src.read(payloadPos, payloadLen)
            var consumed = 0
            for (seg in lacing) {
                val segLen = seg.toInt() and 0xFF
                for (i in 0 until segLen) packet.add(payload[consumed + i])
                consumed += segLen
                if (segLen < SEGMENT_TERMINATOR) {
                    val result = tryCommentPacket(packet.toByteArray())
                    if (result != null) return result
                    packet = ArrayList(256)
                }
            }
            pos += PAGE_HEADER_SIZE + segCount + payloadLen
        }
        return ParsedTags()
    }

    private fun tryCommentPacket(bytes: ByteArray): ParsedTags? {
        val isVorbis =
            bytes.size > VORBIS_COMMENT_PREFIX &&
                bytes[0].toInt() == 0x03 &&
                String(bytes, 1, 6, Charsets.ISO_8859_1) == "vorbis"
        val isOpus =
            bytes.size > OPUS_TAGS_PREFIX &&
                String(bytes, 0, 8, Charsets.ISO_8859_1) == "OpusTags"
        if (!isVorbis && !isOpus) return null
        val skip = if (isVorbis) VORBIS_COMMENT_PREFIX else OPUS_TAGS_PREFIX
        return VorbisComments.parse(bytes.copyOfRange(skip, bytes.size))
    }
}
