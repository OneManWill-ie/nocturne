package dev.nocturne.library.tags

/**
 * ID3v2.2 to v2.4 parser: text frames, TXXX (ReplayGain), POPM (ratings).
 * v2.2 frames are handed on under their v2.3 names.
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
    private const val OLD_FRAME_HEADER = 6
    private const val FORMAT_FLAGS = 9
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
                "TSST" -> builder.apply("DISCSUBTITLE", textFrame(payload))
                "TDRC", "TYER" -> builder.apply("DATE", textFrame(payload))
                "TCON" -> builder.apply("GENRE", Genres.named(textFrame(payload)))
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

    /** Visits each frame of a leading tag, unpacked and under its v2.3/v2.4 name. */
    internal fun forEachFrame(
        src: TagSource,
        visit: (frameId: String, payload: ByteArray) -> Unit,
    ) {
        if (src.length < HEADER_SIZE) return
        val head = src.read(0, HEADER_SIZE)
        if (String(head, 0, 3, Charsets.ISO_8859_1) != MAGIC) return
        val major = head[3].toInt() and 0xFF
        if (major !in 2..4) return
        val flags = head[5].toInt() and 0xFF
        // A tag cut short still gives up the frames that are there.
        val tagSize = minOf(syncsafe(head, 6).toLong(), src.length - HEADER_SIZE).toInt()
        val raw = src.read(HEADER_SIZE.toLong(), tagSize)
        val unsynced = flags and FLAG_UNSYNC != 0
        // Up to v2.3 the whole tag is unsynchronised at once; v2.4 does it frame by frame.
        val body = if (unsynced && major < 4) Id3Frames.deunsync(raw) else raw

        var pos = 0
        if (major > 2 && flags and FLAG_EXTENDED != 0) {
            pos = skipExtendedHeader(body, pos, major)
        }

        val nameSize = if (major == 2) 3 else 4
        val headerSize = if (major == 2) OLD_FRAME_HEADER else HEADER_SIZE
        while (pos + headerSize <= body.size) {
            val name = String(body, pos, nameSize, Charsets.ISO_8859_1)
            if (!name[0].isLetter()) break // padding reached
            val frameSize = frameSize(body, pos, major)
            val dataStart = pos + headerSize
            if (frameSize < 0 || frameSize > body.size - dataStart) break
            val stored = body.copyOfRange(dataStart, dataStart + frameSize)
            if (major == 2) {
                visit(Id3Frames.newName(name), if (name == "PIC") Id3Frames.picture(stored) else stored)
            } else {
                val format = body[pos + FORMAT_FLAGS].toInt() and 0xFF
                Id3Frames.unpack(major, format, stored, unsynced)?.let { visit(name, it) }
            }
            pos = dataStart + frameSize
        }
    }

    private fun frameSize(
        body: ByteArray,
        pos: Int,
        major: Int,
    ): Int {
        if (major == 2) return (u32Be(body, pos + 2) and 0xFFFFFF)
        if (major == 3) return u32Be(body, pos + 4)
        val safe = syncsafe(body, pos + 4)
        val plain = u32Be(body, pos + 4)
        // Some taggers wrote v2.4 sizes the v2.3 way: believe whichever lands on a frame.
        if (safe == plain || frameAt(body, pos + HEADER_SIZE + safe)) return safe
        return if (frameAt(body, pos + HEADER_SIZE + plain)) plain else safe
    }

    private fun isNameByte(c: Char): Boolean = c in 'A'..'Z' || c in '0'..'9'

    /** Whether a frame, padding or the end of the tag starts at [at]. */
    private fun frameAt(
        body: ByteArray,
        at: Int,
    ): Boolean {
        if (at < 0 || at > body.size) return false
        if (at == body.size || body[at].toInt() == 0) return true
        return at + 4 <= body.size && (at until at + 4).all { isNameByte(body[it].toInt().toChar()) }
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
            "DISCNAME", "DISCSUBTITLE", "BANDMEMBERS",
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
}
