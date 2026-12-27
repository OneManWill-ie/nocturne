@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

/**
 * Embedded lyrics as text, synced or not: Vorbis comments (FLAC, Ogg, Opus),
 * ID3 USLT and TXXX, MP4 lyric atoms and APE items. Taggers disagree on the
 * name, so every one in use is taken.
 */
object LyricsExtractor {
    internal val NAMES = setOf("LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS", "SYNCEDLYRICS", "SYNCED LYRICS")

    /** Names the user has lyrics saved under besides the usual ones, in capitals. */
    @Volatile
    var alsoNames: Set<String> = emptySet()

    /** [also] is looked under too, as are [alsoNames]. */
    fun extract(
        source: TagSource,
        also: Set<String> = emptySet(),
    ): List<String> {
        if (source.length < 8L) return emptyList()
        val names = NAMES + alsoNames + also.map { it.uppercase() }
        val src = TagParser.tagsIn(source)
        val head = src.read(0, 8)
        val found =
            when {
                String(head, 0, 3, Charsets.ISO_8859_1) == "ID3" -> id3(src, names)
                String(head, 0, 4, Charsets.ISO_8859_1) == "fLaC" -> comments(FlacParser.commentBlock(src), names)
                String(head, 0, 4, Charsets.ISO_8859_1) == "OggS" -> comments(OggParser.commentBlock(src), names)
                String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> Mp4Parser.lyrics(src)
                else -> ape(src, names)
            }
        return found.filter { it.isNotBlank() }
    }

    private fun comments(
        block: ByteArray?,
        names: Set<String>,
    ): List<String> {
        val found = mutableListOf<String>()
        if (block == null) return found
        VorbisComments.forEachEntry(block) { key, value ->
            if (key.uppercase() in names) found.add(value)
        }
        return found
    }

    private fun id3(
        src: TagSource,
        names: Set<String>,
    ): List<String> {
        val found = mutableListOf<String>()
        Id3v2Parser.forEachFrame(src) { frameId, payload ->
            when (frameId) {
                // Encoding, three letters of language, a description, then the words.
                "USLT" -> Id3v2Parser.described(payload, 4)?.let { found.add(it.second) }
                "TXXX" ->
                    Id3v2Parser.described(payload, 1)
                        ?.takeIf { it.first.uppercase() in names }
                        ?.let { found.add(it.second) }
            }
        }
        return found
    }

    private fun ape(
        src: TagSource,
        names: Set<String>,
    ): List<String> {
        val found = mutableListOf<String>()
        ApeParser.forEachItem(src) { key, value ->
            if (key.uppercase() in names) found.add(value)
        }
        return found
    }
}
