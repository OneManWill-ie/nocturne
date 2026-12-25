@file:Suppress(
    "MagicNumber",
    "TooManyFunctions",
    "ReturnCount",
    "CyclomaticComplexMethod",
    "NestedBlockDepth",
    "LoopWithTooManyJumpStatements",
) // byte-level format code

package dev.nocturne.library.tags

/**
 * Ogg (Vorbis/Opus): walks "OggS" pages, reassembles packets from the
 * lacing values, and parses the comment-header packet ("\u0003vorbis" or
 * "OpusTags"). CRCs are not validated (tolerant read of real-world files).
 * Real Opus files carry large comment packets (embedded art), so packet
 * accumulation uses a growable byte buffer, not boxed bytes.
 */
object OggParser {
    private const val PAGE_MAGIC = "OggS"
    private const val PAGE_HEADER_SIZE = 27
    private const val SEGMENT_TERMINATOR = 255
    private const val VORBIS_COMMENT_PREFIX = 7 // 0x03 "vorbis"
    private const val OPUS_TAGS_PREFIX = 8 // "OpusTags"

    private const val OPUS_GAIN_OFFSET = 16
    private const val OPUS_GAIN_STEPS_PER_DB = 256.0

    fun parse(src: TagSource): ParsedTags {
        val comments = commentBlock(src) ?: return ParsedTags()
        return VorbisComments.parse(comments, opusHeaderDb(src))
    }

    /** The output gain in the OpusHead packet that opens the first page. */
    private fun opusHeaderDb(src: TagSource): Double? {
        val segments = src.read(0, PAGE_HEADER_SIZE)[26].toInt() and 0xFF
        val start = (PAGE_HEADER_SIZE + segments).toLong()
        if (start + OPUS_GAIN_OFFSET + 2 > src.length) return null
        val head = src.read(start, OPUS_GAIN_OFFSET + 2)
        if (String(head, 0, 8, Charsets.ISO_8859_1) != "OpusHead") return null
        val low = head[OPUS_GAIN_OFFSET].toInt() and 0xFF
        val steps = (head[OPUS_GAIN_OFFSET + 1].toInt() shl 8) or low // signed
        return steps / OPUS_GAIN_STEPS_PER_DB
    }

    /** The Vorbis comment structure from the comment-header packet, prefix stripped. */
    internal fun commentBlock(src: TagSource): ByteArray? {
        if (src.length < PAGE_HEADER_SIZE) return null
        val magic = src.read(0, 4)
        if (String(magic, Charsets.ISO_8859_1) != PAGE_MAGIC) return null

        var pos = 0L
        // FLAC inside Ogg keeps its comments as a FLAC metadata block.
        var flac = false
        var first = true
        val packet = PacketBuffer()
        while (pos + PAGE_HEADER_SIZE <= src.length) {
            val header = src.read(pos, PAGE_HEADER_SIZE)
            if (String(header, 0, 4, Charsets.ISO_8859_1) != PAGE_MAGIC) break
            if (header[4].toInt() != 0) break // unknown Ogg version
            val segCount = header[26].toInt() and 0xFF
            if (segCount == 0) break
            val lacing = src.read(pos + PAGE_HEADER_SIZE, segCount)
            val payloadLen = lacing.sumOf { it.toInt() and 0xFF }
            if (payloadLen <= 0 || pos + PAGE_HEADER_SIZE + segCount + payloadLen > src.length) break

            val payload = src.read(pos + PAGE_HEADER_SIZE + segCount, payloadLen)
            var consumed = 0
            for (seg in lacing) {
                val segLen = seg.toInt() and 0xFF
                packet.append(payload, consumed, segLen)
                consumed += segLen
                if (segLen < SEGMENT_TERMINATOR) {
                    val bytes = packet.toByteArray()
                    if (first) flac = isFlac(bytes)
                    first = false
                    val result = if (flac) tryFlacComment(bytes) else tryCommentPacket(bytes)
                    if (result != null) return result
                    packet.clear()
                }
            }
            pos += PAGE_HEADER_SIZE + segCount + payloadLen
        }
        return null
    }

    private fun tryCommentPacket(bytes: ByteArray): ByteArray? {
        val isVorbis =
            bytes.size > VORBIS_COMMENT_PREFIX &&
                bytes[0].toInt() == 0x03 &&
                String(bytes, 1, 6, Charsets.ISO_8859_1) == "vorbis"
        val isOpus =
            bytes.size > OPUS_TAGS_PREFIX &&
                String(bytes, 0, 8, Charsets.ISO_8859_1) == "OpusTags"
        if (!isVorbis && !isOpus) return null
        val skip = if (isVorbis) VORBIS_COMMENT_PREFIX else OPUS_TAGS_PREFIX
        return bytes.copyOfRange(skip, bytes.size)
    }

    private fun isFlac(bytes: ByteArray): Boolean =
        bytes.size > 5 && bytes[0].toInt() == 0x7F && String(bytes, 1, 4, Charsets.ISO_8859_1) == "FLAC"

    /** A metadata block of type 4, after its four-byte header. */
    private fun tryFlacComment(bytes: ByteArray): ByteArray? =
        if (bytes.size > 4 && bytes[0].toInt() and 0x7F == 4) bytes.copyOfRange(4, bytes.size) else null

    /** Growable byte buffer for multi-page packet reassembly. */
    private class PacketBuffer {
        private var data = ByteArray(INITIAL_CAPACITY)
        private var size = 0

        fun append(
            source: ByteArray,
            offset: Int,
            count: Int,
        ) {
            if (count <= 0) return
            if (size + count > data.size) {
                var capacity = data.size
                while (capacity < size + count) capacity *= GROWTH_FACTOR
                data = data.copyOf(capacity)
            }
            System.arraycopy(source, offset, data, size, count)
            size += count
        }

        fun toByteArray(): ByteArray = data.copyOf(size)

        fun clear() {
            size = 0
        }

        private companion object {
            const val INITIAL_CAPACITY = 512
            const val GROWTH_FACTOR = 2
        }
    }
}
