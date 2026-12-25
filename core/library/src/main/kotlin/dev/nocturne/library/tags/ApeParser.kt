@file:Suppress("MagicNumber", "ReturnCount", "TooManyFunctions")

package dev.nocturne.library.tags

/**
 * APEv2 (WavPack / Musepack / old APE): footer at EOF, items before it.
 * Keys are mapped onto the Vorbis-comment builder for one shared model.
 */
object ApeParser {
    private const val MAGIC = "APETAGEX"
    private const val FOOTER_SIZE = 32
    private const val MAX_ITEMS = 10_000
    private const val MAX_TAG_SIZE = 8 * 1024 * 1024
    private const val APE_FLAG_BINARY = Int.MIN_VALUE // 0x80000000 bit set = binary value

    // APE key (lowercase) -> vorbis-comment key
    private val KEY_MAP =
        mapOf(
            "title" to "TITLE",
            "artist" to "ARTIST",
            "album" to "ALBUM",
            "album artist" to "ALBUMARTIST",
            "albumartist" to "ALBUMARTIST",
            "album_artist" to "ALBUMARTIST",
            "track" to "TRACKNUMBER",
            "tracknumber" to "TRACKNUMBER",
            "disc" to "DISCNUMBER",
            "discnumber" to "DISCNUMBER",
            "year" to "DATE",
            "date" to "DATE",
            "genre" to "GENRE",
        )

    fun parse(src: TagSource): ParsedTags {
        val builder = VorbisComments.Builder()
        forEachItem(src) { key, value -> builder.apply(KEY_MAP[key.lowercase()] ?: key.uppercase(), value.trim()) }
        return builder.build()
    }

    /** Visits each text item of the tag at the end of the file; binary ones come empty. */
    internal fun forEachItem(
        src: TagSource,
        visit: (key: String, value: String) -> Unit,
    ) {
        if (src.length < FOOTER_SIZE) return
        val footer = src.read(src.length - FOOTER_SIZE, FOOTER_SIZE)
        if (String(footer, 0, 8, Charsets.ISO_8859_1) != MAGIC) return

        // Footer layout: magic(8) version(4)@8 size(4)@12 count(4)@16 flags(4)@20 reserved(8)@24
        val size = u32Le(footer, 12) // total tag size, footer included
        val count = u32Le(footer, 16)
        if (size < FOOTER_SIZE || size > MAX_TAG_SIZE || size > src.length) return

        val itemsEnd = src.length - FOOTER_SIZE
        val itemsStart = itemsEnd - (size - FOOTER_SIZE)
        if (itemsStart < 0) return

        val repeats = if (count in 0..MAX_ITEMS) count.toInt() else 0
        var pos = itemsStart.toInt()
        repeat(repeats) {
            if (pos + 8 > itemsEnd.toInt()) return@repeat
            val valueSize = u32Le(src.read(pos.toLong(), 4), 0).toInt()
            val flags = u32Le(src.read((pos + 4).toLong(), 4), 0).toInt()
            val keyStart = pos + 8
            val keyEnd = findZero(src, keyStart.toLong(), itemsEnd)
            if (keyEnd < 0 || valueSize < 0) return
            val key = String(src.read(keyStart.toLong(), (keyEnd - keyStart).toInt()), Charsets.US_ASCII)
            val valueStart = keyEnd + 1
            if (valueStart + valueSize > itemsEnd.toInt()) return
            // flags bit 31 = binary value; text is UTF-8 otherwise
            val value =
                if (flags and APE_FLAG_BINARY != 0) {
                    ""
                } else {
                    String(src.read(valueStart.toLong(), valueSize), Charsets.UTF_8)
                }
            visit(key, value)
            pos = valueStart + valueSize
        }
    }

    private fun findZero(
        src: TagSource,
        from: Long,
        to: Long,
    ): Int {
        var pos = from
        while (pos < to) {
            if (src.read(pos, 1)[0].toInt() == 0) return pos.toInt()
            pos++
        }
        return -1
    }

    private fun u32Le(
        b: ByteArray,
        at: Int,
    ): Long =
        (b[at].toLong() and 0xFF) or
            ((b[at + 1].toLong() and 0xFF) shl 8) or
            ((b[at + 2].toLong() and 0xFF) shl 16) or
            ((b[at + 3].toLong() and 0xFF) shl 24)
}
