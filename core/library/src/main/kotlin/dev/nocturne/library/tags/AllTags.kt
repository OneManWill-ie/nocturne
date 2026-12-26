@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

/**
 * Every text tag of a file under one set of names (the Vorbis ones, as
 * MusicBrainz Picard writes them), so that a setting can ask for any of them.
 */
object AllTags {
    fun extract(source: TagSource): Map<String, List<String>> {
        if (source.length < 8L) return emptyMap()
        val src = TagParser.tagsIn(source)
        val head = src.read(0, 8)
        val found = Found()
        when {
            Chunked.isWav(src) || Chunked.isAiff(src) -> Unit // only the text chunks, below
            String(head, 0, 3, Charsets.ISO_8859_1) == "ID3" -> id3(src, found)
            String(head, 0, 4, Charsets.ISO_8859_1) == "fLaC" -> comments(FlacParser.commentBlock(src), found)
            String(head, 0, 4, Charsets.ISO_8859_1) == "OggS" -> comments(OggParser.commentBlock(src), found)
            String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> Mp4Parser.forEachText(src, found::add)
            else -> ApeParser.forEachItem(src) { key, value -> found.add(APE_NAMES[tagName(key)] ?: key, value) }
        }
        if (Chunked.isWav(source) || Chunked.isAiff(source)) {
            Chunked.textItems(source)
                .filterNot { it.first in found.tags }
                .forEach { found.add(it.first, it.second) }
        }
        return found.tags
    }

    private fun comments(
        block: ByteArray?,
        found: Found,
    ) {
        if (block != null) VorbisComments.forEachEntry(block, found::add)
    }

    private fun id3(
        src: TagSource,
        found: Found,
    ) = Id3v2Parser.forEachFrame(src) { frameId, payload ->
        when {
            // A description, then the value.
            frameId == "TXXX" -> Id3v2Parser.described(payload, 1)?.let { found.add(it.first, it.second) }
            frameId == "COMM" -> Id3v2Parser.described(payload, 4)?.let { found.add("COMMENT", it.second) }
            frameId == "UFID" -> identifier(payload)?.let { found.add("MUSICBRAINZ_TRACKID", it) }
            frameId == "TCON" -> found.add("GENRE", Genres.named(Id3v2Parser.textFrame(payload)))
            frameId.startsWith("T") -> found.add(ID3_NAMES[frameId] ?: frameId, Id3v2Parser.textFrame(payload))
        }
    }

    /** MusicBrainz's id for the recording, which ID3 keeps in a frame of its own. */
    private fun identifier(payload: ByteArray): String? {
        val end = payload.indexOf(0)
        if (end < 0 || String(payload, 0, end, Charsets.ISO_8859_1) != "http://musicbrainz.org") return null
        return String(payload, end + 1, payload.size - end - 1, Charsets.ISO_8859_1)
    }

    private class Found {
        val tags = linkedMapOf<String, List<String>>()

        fun add(
            key: String,
            value: String,
        ) {
            val values = value.split('\u0000').map(String::trim).filter(String::isNotEmpty)
            // Pictures and lyrics kept as text are of no use as a field.
            if (values.isEmpty() || value.length > LONGEST) return
            val name = tagName(key)
            tags[name] = (tags[name].orEmpty() + values).distinct()
        }
    }

    private const val LONGEST = 500

    private val ID3_NAMES =
        mapOf(
            "TIT1" to "GROUPING",
            "TIT2" to "TITLE",
            "TIT3" to "SUBTITLE",
            "TPE1" to "ARTIST",
            "TPE2" to "ALBUMARTIST",
            "TPE3" to "CONDUCTOR",
            "TPE4" to "REMIXER",
            "TALB" to "ALBUM",
            "TRCK" to "TRACKNUMBER",
            "TPOS" to "DISCNUMBER",
            "TSST" to "DISCSUBTITLE",
            "TDRC" to "DATE",
            "TYER" to "DATE",
            "TCON" to "GENRE",
            "TCOM" to "COMPOSER",
            "TEXT" to "LYRICIST",
            "TPUB" to "LABEL",
            "TBPM" to "BPM",
            "TSRC" to "ISRC",
            "TMOO" to "MOOD",
            "TLAN" to "LANGUAGE",
            "TCMP" to "COMPILATION",
        )

    private val APE_NAMES = mapOf("TRACK" to "TRACKNUMBER", "DISC" to "DISCNUMBER", "YEAR" to "DATE")
}

/** A tag name as it is looked up: "Album Artist" and "albumartist" are one. */
fun tagName(raw: String): String {
    val name = raw.trim().uppercase().replace(' ', '_')
    return when {
        // "MusicBrainz Track Id" in one format is MUSICBRAINZ_TRACKID in another.
        name.startsWith(MUSICBRAINZ) -> "${MUSICBRAINZ}_" + name.removePrefix(MUSICBRAINZ).replace("_", "")
        name == "ALBUM_ARTIST" -> "ALBUMARTIST"
        else -> name
    }
}

private const val MUSICBRAINZ = "MUSICBRAINZ"
