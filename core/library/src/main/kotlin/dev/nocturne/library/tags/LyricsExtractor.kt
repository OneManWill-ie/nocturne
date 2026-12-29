@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

/** Lyrics a file's tags hold, and the name they are under there. */
data class TaggedLyrics(val name: String, val text: String)

/**
 * Embedded lyrics as text, synced or not: Vorbis comments (FLAC, Ogg, Opus),
 * ID3 USLT and TXXX, MP4 lyric atoms and APE items. Taggers disagree on the
 * name, so every one in use is taken.
 */
object LyricsExtractor {
    internal val NAMES = setOf("LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS", "SYNCEDLYRICS", "SYNCED LYRICS")

    private const val USLT_NAME = "UNSYNCEDLYRICS"
    private const val MP4_NAME = "LYRICS"

    /** Names the user has lyrics saved under besides the usual ones, in capitals. */
    @Volatile
    var alsoNames: Set<String> = emptySet()

    /** [also] is looked under too, as are [alsoNames]. */
    fun extract(
        source: TagSource,
        also: Set<String> = emptySet(),
    ): List<String> = named(source, also).map { it.text }

    /** As [extract], saying which tag each came from; a USLT frame counts as UNSYNCEDLYRICS. */
    fun named(
        source: TagSource,
        also: Set<String> = emptySet(),
    ): List<TaggedLyrics> {
        if (source.length < 8L) return emptyList()
        val names = NAMES + alsoNames + also.map { it.uppercase() }
        val src = TagParser.tagsIn(source)
        val head = src.read(0, 8)
        val found =
            when {
                String(head, 0, 3, Charsets.ISO_8859_1) == "ID3" -> id3(src, names)
                String(head, 0, 4, Charsets.ISO_8859_1) == "fLaC" -> comments(FlacParser.commentBlock(src), names)
                String(head, 0, 4, Charsets.ISO_8859_1) == "OggS" -> comments(OggParser.commentBlock(src), names)
                String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" ->
                    Mp4Parser.lyrics(src).map { TaggedLyrics(MP4_NAME, it) }
                else -> ape(src, names)
            }
        return found.filter { it.text.isNotBlank() }
    }

    private fun comments(
        block: ByteArray?,
        names: Set<String>,
    ): List<TaggedLyrics> {
        val found = mutableListOf<TaggedLyrics>()
        if (block == null) return found
        VorbisComments.forEachEntry(block) { key, value ->
            if (key.uppercase() in names) found.add(TaggedLyrics(key.uppercase(), value))
        }
        return found
    }

    private fun id3(
        src: TagSource,
        names: Set<String>,
    ): List<TaggedLyrics> {
        val found = mutableListOf<TaggedLyrics>()
        Id3v2Parser.forEachFrame(src) { frameId, payload ->
            when (frameId) {
                // Encoding, three letters of language, a description, then the words.
                "USLT" ->
                    Id3v2Parser.described(payload, 4)?.let { found.add(TaggedLyrics(USLT_NAME, it.second)) }
                "TXXX" ->
                    Id3v2Parser.described(payload, 1)
                        ?.takeIf { it.first.uppercase() in names }
                        ?.let { found.add(TaggedLyrics(it.first.uppercase(), it.second)) }
            }
        }
        return found
    }

    private fun ape(
        src: TagSource,
        names: Set<String>,
    ): List<TaggedLyrics> {
        val found = mutableListOf<TaggedLyrics>()
        ApeParser.forEachItem(src) { key, value ->
            if (key.uppercase() in names) found.add(TaggedLyrics(key.uppercase(), value))
        }
        return found
    }
}
