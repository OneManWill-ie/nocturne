package dev.nocturne.library.tags

/**
 * ID3v2.3 / ID3v2.4 parser: text frames, TXXX (ReplayGain), POPM (ratings).
 * ID3v2.2 is intentionally unsupported (returns empty tags) — pre-2000
 * format, not worth the third frame-id dialect for v1.
 */
@Suppress(
    "MagicNumber",
    "TooManyFunctions",
    "LongMethod",
    "ReturnCount",
    "CyclomaticComplexMethod",
    "NestedBlockDepth",
    "LoopWithTooManyJumpStatements",
) // byte-level format code: early returns and offsets are the idiom
object Id3v2Parser {
    private const val HEADER_SIZE = 10
    private const val MAGIC = "ID3"
    private const val FLAG_UNSYNC = 0x80
    private const val FLAG_EXTENDED = 0x40

    fun parse(src: TagSource): ParsedTags {
        val builder = VorbisComments.Builder()
        var popmBest = 0
        var hasPopm = false

        forEachFrame(src) { frameId, payload ->
            when (frameId) {
                "TIT2" -> builder.apply("TITLE", textFrame(payload))
                "TPE1" -> builder.apply("ARTIST", textFrame(payload))
                "TALB" -> builder.apply("ALBUM", textFrame(payload))
                "TPE2" -> builder.apply("ALBUMARTIST", textFrame(payload))
                "TRCK" -> builder.apply("TRACKNUMBER", textFrame(payload))
                "TPOS" -> builder.apply("DISCNUMBER", textFrame(payload))
                "TDRC", "TYER" -> builder.apply("DATE", textFrame(payload))
                "TCON" -> builder.apply("GENRE", textFrame(payload))
                "TXXX" -> applyTxxx(builder, payload)
                "POPM" -> {
                    val stars = applyPopm(payload)
                    if (stars != null) {
                        hasPopm = true
                        if (stars > popmBest) popmBest = stars
                    }
                }
            }
        }

        val tags = builder.build()
        return if (hasPopm) tags.copy(ratingStars = popmBest) else tags
    }

    /** Visits each frame of a leading v2.3/v2.4 tag. */
    internal fun forEachFrame(
        src: TagSource,
        visit: (frameId: String, payload: ByteArray) -> Unit,
    ) {
        if (src.length < HEADER_SIZE) return
        val head = src.read(0, HEADER_SIZE)
        if (String(head, 0, 3, Charsets.ISO_8859_1) != MAGIC) return
        val major = head[3].toInt() and 0xFF
        if (major < 3) return // v2.2 unsupported
        val flags = head[5].toInt() and 0xFF
        val tagSize = syncsafe(head, 6)
        val raw = src.read(HEADER_SIZE.toLong(), tagSize)
        val body = if (flags and FLAG_UNSYNC != 0 && major == 3) deunsync(raw) else raw

        var pos = 0
        if (flags and FLAG_EXTENDED != 0) {
            pos = skipExtendedHeader(body, pos, major)
        }

        while (pos + HEADER_SIZE <= body.size) {
            val frameId = String(body, pos, 4, Charsets.ISO_8859_1)
            if (!frameId[0].isLetter()) break // padding reached
            val frameSize = if (major == 4) syncsafe(body, pos + 4) else u32Be(body, pos + 4)
            val dataStart = pos + HEADER_SIZE
            if (frameSize < 0 || dataStart + frameSize > body.size) break
            visit(frameId, body.copyOfRange(dataStart, dataStart + frameSize))
            pos = dataStart + frameSize
        }
    }

    // -- frame payload readers -------------------------------------------------

    internal fun textFrame(payload: ByteArray): String {
        if (payload.isEmpty()) return ""
        val encoding = payload[0].toInt() and 0xFF
        // A v2.4 frame may hold several values, NULs between them; the builder sorts that out.
        return decode(encoding, payload, 1, payload.size - 1).trim { it == '\u0000' || it.isWhitespace() }
    }

    /**
     * A frame holding a description and then text, as TXXX and USLT do; the
     * description starts [at] bytes in. Null if the frame is cut short.
     */
    internal fun described(
        payload: ByteArray,
        at: Int,
    ): Pair<String, String>? {
        if (payload.size <= at) return null
        val encoding = payload[0].toInt() and 0xFF
        val descEnd = findTerminator(payload, at, encoding)
        if (descEnd < 0) return null
        val valueStart = descEnd + terminatorSize(encoding)
        if (valueStart > payload.size) return null
        val value = decode(encoding, payload, valueStart, payload.size - valueStart)
        return decode(encoding, payload, at, descEnd - at) to value.trimEnd { it == '\u0000' }
    }

    private fun applyTxxx(
        builder: VorbisComments.Builder,
        payload: ByteArray,
    ) {
        val (desc, value) = described(payload, 1) ?: return
        val key = desc.uppercase()
        when (key) {
            "REPLAYGAIN_TRACK_GAIN", "REPLAYGAIN_TRACK_PEAK",
            "REPLAYGAIN_ALBUM_GAIN", "REPLAYGAIN_ALBUM_PEAK",
            "REPLAYGAIN_REFERENCE_LOUDNESS",
            -> builder.apply(key, value.substringBefore('\u0000').trim())
        }
    }

    private fun applyPopm(payload: ByteArray): Int? {
        // email (latin-1, NUL-terminated) + rating byte + optional counter
        var i = 0
        while (i < payload.size && payload[i].toInt() != 0) i++
        if (i >= payload.size || i + 1 >= payload.size) return null
        val ratingByte = payload[i + 1].toInt() and 0xFF
        return Ratings.popmToStars(ratingByte)
    }

    // -- encoding helpers -------------------------------------------------------

    private fun decode(
        encoding: Int,
        b: ByteArray,
        from: Int,
        length: Int,
    ): String {
        if (length <= 0) return ""
        return when (encoding) {
            0 -> String(b, from, length, Charsets.ISO_8859_1)
            1 -> utf16(b, from, length)
            2 -> String(b, from, length, Charsets.UTF_16BE)
            else -> String(b, from, length, Charsets.UTF_8)
        }
    }

    private fun utf16(
        b: ByteArray,
        from: Int,
        length: Int,
    ): String {
        val lead = b[from].toInt() and 0xFF
        val second = b[from + 1].toInt() and 0xFF
        val charset = if (lead == 0xFF && second == 0xFE) Charsets.UTF_16LE else Charsets.UTF_16BE
        // Each string carries its own byte-order mark, which is not part of the text.
        return String(b, from, length, charset).removePrefix("\uFEFF")
    }

    private fun terminatorSize(encoding: Int): Int = if (encoding == 1 || encoding == 2) 2 else 1

    private fun findTerminator(
        b: ByteArray,
        from: Int,
        encoding: Int,
    ): Int {
        val step = terminatorSize(encoding)
        var i = from
        while (i + step <= b.size) {
            val allZero = (0 until step).all { offset -> b[i + offset].toInt() == 0 }
            if (allZero) return i // START of the terminator run (callers add step themselves)
            i += step
        }
        return -1
    }

    private fun skipExtendedHeader(
        body: ByteArray,
        pos: Int,
        major: Int,
    ): Int {
        if (pos + 4 > body.size) return body.size
        val size = syncsafe(body, pos)
        if (size < 0) return body.size
        // v2.3: size counts the 4 length bytes themselves as well (6 or 10 total);
        // v2.4: size includes itself. Best-effort skip for both.
        return (pos + (if (major == 3) size + 4 else size).toInt()).coerceAtMost(body.size)
    }

    // -- number helpers ---------------------------------------------------------

    private fun syncsafe(
        b: ByteArray,
        at: Int,
    ): Int {
        if (at + 4 > b.size) return -1
        return ((b[at].toInt() and 0x7F) shl 21) or
            ((b[at + 1].toInt() and 0x7F) shl 14) or
            ((b[at + 2].toInt() and 0x7F) shl 7) or
            (b[at + 3].toInt() and 0x7F)
    }

    private fun u32Be(
        b: ByteArray,
        at: Int,
    ): Int {
        if (at + 4 > b.size) return -1
        return ((b[at].toInt() and 0xFF) shl 24) or
            ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or
            (b[at + 3].toInt() and 0xFF)
    }

    /** v2.3 whole-tag unsynchronization: FF 00 -> FF. */
    private fun deunsync(raw: ByteArray): ByteArray {
        val out = ByteArray(raw.size)
        var o = 0
        var i = 0
        while (i < raw.size) {
            out[o++] = raw[i]
            if (raw[i].toInt() and 0xFF == 0xFF && i + 1 < raw.size && raw[i + 1].toInt() == 0) i++
            i++
        }
        return out.copyOf(o)
    }
}
