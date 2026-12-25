@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

/** Part of another source, so a parser can read a tag that sits inside a file. */
internal class SliceTagSource(
    private val whole: TagSource,
    private val start: Long,
    override val length: Long,
) : TagSource {
    override fun read(
        offset: Long,
        size: Int,
    ): ByteArray {
        require(offset >= 0 && size >= 0 && offset + size <= length) {
            "read [$offset,${offset + size}) outside $length"
        }
        return whole.read(start + offset, size)
    }
}

/**
 * WAV (RIFF, or RF64 past 4 GB) and AIFF: a file of named chunks. Tags are
 * an ID3 tag in a chunk of its own, and the formats' plain text chunks.
 */
internal object Chunked {
    private const val FIRST_CHUNK = 12L
    private const val CHUNK_HEADER = 8
    private const val UNKNOWN_SIZE = 0xFFFFFFFFL
    private const val LARGEST_TEXT = 64 * 1024

    class Chunk(val id: String, val at: Long, val size: Long)

    private val WAV_NAMES =
        mapOf(
            "INAM" to "TITLE",
            "IART" to "ARTIST",
            "IAAR" to "ALBUMARTIST",
            "IPRD" to "ALBUM",
            "IGNR" to "GENRE",
            "ICRD" to "DATE",
            "ITRK" to "TRACKNUMBER",
            "IPRT" to "TRACKNUMBER",
            "ICMT" to "COMMENT",
        )
    private val AIFF_NAMES = mapOf("NAME" to "TITLE", "AUTH" to "ARTIST", "ANNO" to "COMMENT")

    fun isWav(src: TagSource): Boolean =
        src.length >= FIRST_CHUNK && text(src, 8, 4) == "WAVE" &&
            text(src, 0, 4).let {
                it == "RIFF" || it == "RF64" || it == "BW64"
            }

    fun isAiff(src: TagSource): Boolean =
        src.length >= FIRST_CHUNK && text(src, 0, 4) == "FORM" &&
            text(src, 8, 4).let {
                it == "AIFF" || it == "AIFC"
            }

    fun chunks(src: TagSource): List<Chunk> {
        val bigEndian = isAiff(src)
        val found = ArrayList<Chunk>()
        var at = FIRST_CHUNK
        // RF64 keeps the sizes that don't fit in 32 bits in a chunk up front.
        var longData: Long? = null
        while (at + CHUNK_HEADER <= src.length) {
            val header = src.read(at, CHUNK_HEADER)
            val id = String(header, 0, 4, Charsets.ISO_8859_1)
            var size = if (bigEndian) be(header, 4, 4) else le(header, 4, 4)
            if (size == UNKNOWN_SIZE) size = longData ?: (src.length - at - CHUNK_HEADER)
            val body = at + CHUNK_HEADER
            val held = minOf(size, src.length - body)
            if (id == "ds64" && held >= 16) longData = le(src.read(body + 8, 8), 0, 8)
            found.add(Chunk(id, body, held))
            at = body + size + (size and 1)
            if (size < 0 || at <= 0) break
        }
        return found
    }

    /** The ID3 tag chunk, if the file has one. */
    fun id3(src: TagSource): TagSource? {
        val chunk =
            chunks(src).firstOrNull {
                it.id.equals("id3 ", ignoreCase = true) && it.size > 10 && text(src, it.at, 3) == "ID3"
            } ?: return null
        return SliceTagSource(src, chunk.at, chunk.size)
    }

    /** The plain text chunks, under the usual tag names. */
    fun textItems(src: TagSource): List<Pair<String, String>> {
        val items = ArrayList<Pair<String, String>>()
        for (chunk in chunks(src)) {
            val aiff = AIFF_NAMES[chunk.id]
            if (aiff != null && isAiff(src)) {
                add(items, aiff, src, chunk.at, chunk.size)
            } else if (chunk.id == "LIST" && chunk.size >= 4 && text(src, chunk.at, 4) == "INFO") {
                infoItems(src, chunk, items)
            }
        }
        return items
    }

    private fun infoItems(
        src: TagSource,
        list: Chunk,
        into: MutableList<Pair<String, String>>,
    ) {
        var at = list.at + 4
        val end = list.at + list.size
        while (at + CHUNK_HEADER <= end) {
            val header = src.read(at, CHUNK_HEADER)
            val size = le(header, 4, 4)
            if (size > end - at - CHUNK_HEADER) break
            val name = WAV_NAMES[String(header, 0, 4, Charsets.ISO_8859_1)]
            if (name != null) add(into, name, src, at + CHUNK_HEADER, size)
            at += CHUNK_HEADER + size + (size and 1)
        }
    }

    private fun add(
        into: MutableList<Pair<String, String>>,
        name: String,
        src: TagSource,
        at: Long,
        size: Long,
    ) {
        if (size <= 0 || size > LARGEST_TEXT) return
        val bytes = src.read(at, size.toInt())
        // Nothing says which encoding these use: UTF-8 if it reads as that.
        val asUtf8 = String(bytes, Charsets.UTF_8)
        val value = if ('\uFFFD' in asUtf8) String(bytes, Charsets.ISO_8859_1) else asUtf8
        val trimmed = value.trim { it == '\u0000' || it.isWhitespace() }
        if (trimmed.isNotEmpty()) into.add(name to trimmed)
    }

    private fun text(
        src: TagSource,
        at: Long,
        size: Int,
    ): String = if (at + size <= src.length) String(src.read(at, size), Charsets.ISO_8859_1) else ""

    fun le(
        b: ByteArray,
        at: Int,
        size: Int,
    ): Long = (size - 1 downTo 0).fold(0L) { total, i -> (total shl 8) or (b[at + i].toLong() and 0xFF) }

    fun be(
        b: ByteArray,
        at: Int,
        size: Int,
    ): Long = (0 until size).fold(0L) { total, i -> (total shl 8) or (b[at + i].toLong() and 0xFF) }
}
