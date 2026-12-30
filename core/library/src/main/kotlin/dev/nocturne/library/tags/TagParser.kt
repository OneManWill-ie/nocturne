@file:Suppress("MagicNumber", "ReturnCount") // signature sniffing

package dev.nocturne.library.tags

/**
 * Format dispatcher: sniffs the container signature and delegates.
 * Unknown formats yield empty tags.
 */
object TagParser {
    fun parse(src: TagSource): ParsedTags {
        if (src.length < 8L) return ParsedTags()
        if (Chunked.isWav(src) || Chunked.isAiff(src)) return chunked(src)
        val tagged = tagsIn(src)
        val head = tagged.read(0, 8)
        return when {
            String(head, 0, 3, Charsets.ISO_8859_1) == "ID3" -> Id3v2Parser.parse(tagged)
            String(head, 0, 4, Charsets.ISO_8859_1) == "fLaC" -> FlacParser.parse(tagged)
            String(head, 0, 4, Charsets.ISO_8859_1) == "OggS" -> OggParser.parse(tagged)
            String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> Mp4Parser.parse(tagged)
            // APE sniffs its own footer; failing that, an old MP3 may have an ID3v1 tag.
            else -> ApeParser.parse(tagged).let { if (it == ParsedTags()) Id3v1.parse(tagged) else it }
        }
    }

    /** The ID3 tag wins; the format's own text chunks fill what it leaves out. */
    private fun chunked(src: TagSource): ParsedTags {
        val id3 = Chunked.id3(src)?.let(Id3v2Parser::parse) ?: ParsedTags()
        val builder = VorbisComments.Builder()
        Chunked.textItems(src).forEach { (key, value) -> builder.apply(key, value) }
        return id3.or(builder.build())
    }

    private fun ParsedTags.or(other: ParsedTags): ParsedTags =
        copy(
            title = title ?: other.title,
            artist = artist ?: other.artist,
            albumArtist = albumArtist ?: other.albumArtist,
            album = album ?: other.album,
            trackNumber = trackNumber ?: other.trackNumber,
            year = year ?: other.year,
            genre = genre ?: other.genre,
            bandMembers = bandMembers ?: other.bandMembers,
        )

    /**
     * Where a file's tags are: the file itself, except for WAV and AIFF (an ID3
     * tag in a chunk) and FLAC with an ID3 tag stuck in front of it.
     */
    fun tagsIn(src: TagSource): TagSource {
        if (src.length < 10L) return src
        if (Chunked.isWav(src) || Chunked.isAiff(src)) return Chunked.id3(src) ?: src
        return flacBehindId3(src) ?: src
    }

    private fun flacBehindId3(src: TagSource): TagSource? {
        val head = src.read(0, 10)
        if (String(head, 0, 3, Charsets.ISO_8859_1) != "ID3") return null
        val size = (6..9).fold(0L) { total, i -> (total shl 7) or (head[i].toLong() and 0x7F) }
        val footer = if (head[5].toInt() and 0x10 != 0) 10L else 0L
        val start = 10L + size + footer
        if (start + 4 > src.length || String(src.read(start, 4), Charsets.ISO_8859_1) != "fLaC") return null
        return SliceTagSource(src, start, src.length - start)
    }
}
