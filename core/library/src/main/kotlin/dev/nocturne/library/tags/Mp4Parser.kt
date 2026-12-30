@file:Suppress("MagicNumber", "TooManyFunctions", "ReturnCount", "LongMethod", "ComplexMethod")

package dev.nocturne.library.tags

/**
 * MP4/M4A: ftyp sniff + box walk to moov/udta/meta/ilst. Reads text atoms,
 * trkn/disk/rtng, and ---- freeform atoms (ReplayGain). Tolerant of both
 * the meta-under-udta and meta-under-moov layouts.
 */
object Mp4Parser {
    private const val FTYP = "ftyp"
    private const val MOOV = "moov"
    private const val UDTA = "udta"
    private const val META = "meta"
    private const val ILST = "ilst"
    private const val DATA = "data"
    private const val NAME = "name"
    private const val FREEFORM = "----"
    private const val BOX_HEADER = 8L
    private const val BOX_HEADER_64 = 16L
    private const val META_SKIP = 4L // meta's version/flags before children
    private const val DATA_PREFIX = 8 // data payload: 4 type + 4 locale, then value

    private data class Box(val type: String, val start: Long, val childrenStart: Long, val end: Long)

    fun parse(src: TagSource): ParsedTags {
        if (src.length < 12L) return ParsedTags()
        if (String(src.read(4, 4), Charsets.ISO_8859_1) != FTYP) return ParsedTags()

        val moov = findBox(src, 0, src.length, MOOV) ?: return ParsedTags()
        val ilst = findIlst(src, moov) ?: return ParsedTags()

        val builder = VorbisComments.Builder()
        var ratingStars: Int? = null

        forEachBox(src, ilst.childrenStart, ilst.end) { item ->
            when (item.type) {
                "\u00A9nam" -> builder.apply("TITLE", textData(src, item))
                "\u00A9ART" -> builder.apply("ARTIST", textData(src, item))
                "\u00A9alb" -> builder.apply("ALBUM", textData(src, item))
                "aART" -> builder.apply("ALBUMARTIST", textData(src, item))
                "\u00A9day" -> builder.apply("DATE", textData(src, item))
                "\u00A9gen" -> builder.apply("GENRE", textData(src, item))
                "gnre" -> builder.apply("GENRE", numberedGenre(valueData(src, item)))
                "trkn" -> builder.apply("TRACKNUMBER", u16At(valueData(src, item), 2))
                "disk" -> builder.apply("DISCNUMBER", u16At(valueData(src, item), 2))
                "rtng" -> ratingStars = ratingValue(valueData(src, item))
                FREEFORM -> applyFreeform(builder, src, item)
            }
        }

        val tags = builder.build()
        return if (ratingStars != null) tags.copy(ratingStars = ratingStars ?: 0) else tags
    }

    /** Every lyric text: the standard atom, and freeform ones named for lyrics. */
    internal fun lyrics(src: TagSource): List<String> {
        if (src.length < 12L || String(src.read(4, 4), Charsets.ISO_8859_1) != FTYP) return emptyList()
        val moov = findBox(src, 0, src.length, MOOV) ?: return emptyList()
        val ilst = findIlst(src, moov) ?: return emptyList()
        val found = mutableListOf<String>()
        forEachBox(src, ilst.childrenStart, ilst.end) { item ->
            when (item.type) {
                "\u00A9lyr" -> found.add(textData(src, item))
                FREEFORM -> freeform(src, item)?.let { if (it.first in LyricsExtractor.NAMES) found.add(it.second) }
            }
        }
        return found
    }

    /** Visits each text item, under its freeform name or the usual one for its atom. */
    internal fun forEachText(
        src: TagSource,
        visit: (key: String, value: String) -> Unit,
    ) {
        if (src.length < 12L || String(src.read(4, 4), Charsets.ISO_8859_1) != FTYP) return
        val moov = findBox(src, 0, src.length, MOOV) ?: return
        val ilst = findIlst(src, moov) ?: return
        forEachBox(src, ilst.childrenStart, ilst.end) { item ->
            when (item.type) {
                FREEFORM -> freeform(src, item)?.let { visit(it.first, it.second) }
                "trkn" -> u16At(valueData(src, item), 2)?.let { visit("TRACKNUMBER", it) }
                "disk" -> u16At(valueData(src, item), 2)?.let { visit("DISCNUMBER", it) }
                else -> TEXT_ATOMS[item.type]?.let { visit(it, textData(src, item)) }
            }
        }
    }

    private val TEXT_ATOMS =
        mapOf(
            "\u00A9nam" to "TITLE",
            "\u00A9ART" to "ARTIST",
            "\u00A9alb" to "ALBUM",
            "aART" to "ALBUMARTIST",
            "\u00A9day" to "DATE",
            "\u00A9gen" to "GENRE",
            "\u00A9wrt" to "COMPOSER",
            "\u00A9cmt" to "COMMENT",
            "\u00A9grp" to "GROUPING",
        )

    /** Whether any track of the file is a picture track: an mp4 that is a video. */
    fun hasVideo(src: TagSource): Boolean {
        if (src.length < 12L || String(src.read(4, 4), Charsets.ISO_8859_1) != FTYP) return false
        val moov = findBox(src, 0, src.length, MOOV) ?: return false
        var video = false
        forEachBox(src, moov.childrenStart, moov.end) { box ->
            if (box.type == "trak" && handler(src, box) == "vide") video = true
        }
        return video
    }

    private fun handler(
        src: TagSource,
        trak: Box,
    ): String? {
        val mdia = findBox(src, trak.childrenStart, trak.end, "mdia") ?: return null
        val hdlr = findBox(src, mdia.childrenStart, mdia.end, "hdlr") ?: return null
        // Version and flags, a zero, then the kind of track.
        if (hdlr.end - hdlr.childrenStart < HANDLER_END) return null
        return String(src.read(hdlr.childrenStart + HANDLER_END - 4, 4), Charsets.ISO_8859_1)
    }

    private const val HANDLER_END = 12L

    private val WANTED_FREEFORM = setOf("DISCNAME", "DISCSUBTITLE", "BANDMEMBERS")

    /** An Apple Lossless track's decoder configuration, from its sample description. */
    fun alacConfig(src: TagSource): ByteArray? {
        if (src.length < 12L || String(src.read(4, 4), Charsets.ISO_8859_1) != FTYP) return null
        val moov = findBox(src, 0, src.length, MOOV) ?: return null
        var found: ByteArray? = null
        forEachBox(src, moov.childrenStart, moov.end) { box ->
            if (box.type == "trak" && found == null) found = alacIn(src, box)
        }
        return found
    }

    private fun alacIn(
        src: TagSource,
        trak: Box,
    ): ByteArray? {
        val path = listOf("mdia", "minf", "stbl", "stsd")
        val stsd =
            path.fold(trak as Box?) { box, name -> box?.let { findBox(src, it.childrenStart, it.end, name) } }
                ?: return null
        // Version, flags and a count come before the descriptions.
        val entry = findBox(src, stsd.childrenStart + 8, stsd.end, "alac") ?: return null
        if (entry.end - entry.childrenStart < AUDIO_ENTRY) return null
        // QuickTime's version 1 entry has sixteen bytes more.
        val version = src.read(entry.childrenStart + 8, 2)[1].toInt()
        val children = entry.childrenStart + AUDIO_ENTRY + if (version == 1) 16 else 0
        val config = findBox(src, children, entry.end, "alac") ?: return null
        val size = config.end - config.childrenStart - 4
        return if (size >= ALAC_CONFIG) src.read(config.childrenStart + 4, size.toInt()) else null
    }

    private const val AUDIO_ENTRY = 28L
    private const val ALAC_CONFIG = 24L

    /** The first `covr` image, if any. */
    internal fun cover(src: TagSource): ByteArray? {
        if (src.length < 12L || String(src.read(4, 4), Charsets.ISO_8859_1) != FTYP) return null
        val moov = findBox(src, 0, src.length, MOOV) ?: return null
        val ilst = findIlst(src, moov) ?: return null
        val covr = findBox(src, ilst.childrenStart, ilst.end, "covr") ?: return null
        return valueData(src, covr)
    }

    // -- ilst item readers ------------------------------------------------------

    /** The old `gnre` atom: ID3v1's number, plus one. */
    private fun numberedGenre(value: ByteArray?): String? = u16At(value, 0)?.let { Genres.byNumber(it.toInt() - 1) }

    /** Every value of a text item, NULs between them when it has several. */
    private fun textData(
        src: TagSource,
        item: Box,
    ): String {
        val values = ArrayList<String>(1)
        forEachBox(src, item.childrenStart, item.end) { child ->
            if (child.type == DATA) {
                dataValue(src, child)?.let { values.add(String(it, Charsets.UTF_8).trim()) }
            }
        }
        return values.joinToString("\u0000")
    }

    private fun valueData(
        src: TagSource,
        item: Box,
    ): ByteArray? {
        var dataBox: Box? = null
        forEachBox(src, item.childrenStart, item.end) { child ->
            if (child.type == DATA && dataBox == null) dataBox = child
        }
        return dataBox?.let { dataValue(src, it) }
    }

    private fun dataValue(
        src: TagSource,
        box: Box,
    ): ByteArray? {
        // data box: childrenStart points at its payload; payload = 4 type + 4 locale + value
        val payloadStart = box.childrenStart
        if (box.end - payloadStart <= DATA_PREFIX) return null
        return src.read(payloadStart + DATA_PREFIX, (box.end - payloadStart - DATA_PREFIX).toInt())
    }

    private fun applyFreeform(
        builder: VorbisComments.Builder,
        src: TagSource,
        item: Box,
    ) {
        val (key, value) = freeform(src, item) ?: return
        val wanted = key.startsWith("REPLAYGAIN_") || key in WANTED_FREEFORM
        if (wanted) builder.apply(key, value.substringBefore('\u0000').trim())
    }

    /** A freeform item's name, upper-cased, and its text. */
    private fun freeform(
        src: TagSource,
        item: Box,
    ): Pair<String, String>? {
        var name: String? = null
        var dataBox: Box? = null
        forEachBox(src, item.childrenStart, item.end) { child ->
            when (child.type) {
                // name box: payload = 4 reserved + key text
                NAME ->
                    if (child.end - child.childrenStart > 4) {
                        val size = (child.end - child.childrenStart - 4).toInt()
                        name = String(src.read(child.childrenStart + 4, size), Charsets.UTF_8)
                    }
                DATA -> if (dataBox == null) dataBox = child
            }
        }
        val key = name?.trim()?.uppercase() ?: return null
        val value = dataBox?.let { dataValue(src, it) } ?: return null
        return key to String(value, Charsets.UTF_8)
    }

    // -- box walking --------------------------------------------------------------

    private fun findIlst(
        src: TagSource,
        moov: Box,
    ): Box? {
        val udta = findBox(src, moov.childrenStart, moov.end, UDTA)
        if (udta != null) {
            val meta = findBox(src, udta.childrenStart, udta.end, META)
            if (meta != null) return findBox(src, meta.childrenStart + META_SKIP, meta.end, ILST)
        }
        val meta = findBox(src, moov.childrenStart, moov.end, META) ?: return null
        return findBox(src, meta.childrenStart + META_SKIP, meta.end, ILST)
    }

    private fun findBox(
        src: TagSource,
        from: Long,
        to: Long,
        wanted: String,
    ): Box? {
        var found: Box? = null
        forEachBox(src, from, to) { box ->
            if (box.type == wanted && found == null) {
                found = box
            }
        }
        return found
    }

    private inline fun forEachBox(
        src: TagSource,
        from: Long,
        to: Long,
        block: (Box) -> Unit,
    ) {
        var pos = from
        while (pos + BOX_HEADER <= to) {
            val header = src.read(pos, BOX_HEADER.toInt())
            val type = String(header, 4, 4, Charsets.ISO_8859_1)
            var size = u32Be(header, 0)
            var headerLen = BOX_HEADER
            if (size == 1L) {
                if (pos + BOX_HEADER_64 > to) return
                val ext = src.read(pos + BOX_HEADER, 8)
                size = u64Be(ext, 0)
                headerLen = BOX_HEADER_64
            } else if (size == 0L) {
                size = to - pos
            }
            if (size < headerLen || pos + size > to) return
            block(Box(type, pos, pos + headerLen, pos + size))
            pos += size
        }
    }

    // -- number helpers ---------------------------------------------------------

    private fun u16At(
        value: ByteArray?,
        at: Int,
    ): String? {
        if (value == null || value.size < at + 2) return null
        val v = ((value[at].toInt() and 0xFF) shl 8) or (value[at + 1].toInt() and 0xFF)
        return if (v > 0) v.toString() else null
    }

    private fun ratingValue(value: ByteArray?): Int? {
        if (value == null || value.isEmpty()) return null
        val v =
            when {
                value.size >= 4 -> u32Be(value, value.size - 4).toInt()
                value.size >= 2 -> u16AtTail(value)
                else -> value[0].toInt() and 0xFF
            }
        return Ratings.mp4ToStars(v)
    }

    private fun u16AtTail(value: ByteArray): Int =
        ((value[value.size - 2].toInt() and 0xFF) shl 8) or (value[value.size - 1].toInt() and 0xFF)

    private fun u32Be(
        b: ByteArray,
        at: Int,
    ): Long {
        if (at + 4 > b.size) return -1L
        return ((b[at].toLong() and 0xFF) shl 24) or
            ((b[at + 1].toLong() and 0xFF) shl 16) or
            ((b[at + 2].toLong() and 0xFF) shl 8) or
            (b[at + 3].toLong() and 0xFF)
    }

    private fun u64Be(
        b: ByteArray,
        at: Int,
    ): Long {
        var out = 0L
        for (i in 0 until 8) out = (out shl 8) or (b[at + i].toLong() and 0xFF)
        return out
    }
}
