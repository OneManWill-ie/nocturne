@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

/**
 * Embedded lyrics as text, synced or not: Vorbis comments (FLAC, Ogg, Opus),
 * ID3 USLT and TXXX, MP4 lyric atoms and APE items. Taggers disagree on the
 * name, so every one in use is taken.
 */
object LyricsExtractor {
    internal val NAMES = setOf("LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS", "SYNCEDLYRICS", "SYNCED LYRICS")

    fun extract(source: TagSource): List<String> {
        if (source.length < 8L) return emptyList()
        val src = TagParser.tagsIn(source)
        val head = src.read(0, 8)
        val found =
            when {
                String(head, 0, 3, Charsets.ISO_8859_1) == "ID3" -> id3(src)
                String(head, 0, 4, Charsets.ISO_8859_1) == "fLaC" -> comments(FlacParser.commentBlock(src))
                String(head, 0, 4, Charsets.ISO_8859_1) == "OggS" -> comments(OggParser.commentBlock(src))
                String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> Mp4Parser.lyrics(src)
                else -> ape(src)
            }
        return found.filter { it.isNotBlank() }
    }

    private fun comments(block: ByteArray?): List<String> {
        val found = mutableListOf<String>()
        if (block == null) return found
        VorbisComments.forEachEntry(block) { key, value ->
            if (key.uppercase() in NAMES) found.add(value)
        }
        return found
    }

    private fun id3(src: TagSource): List<String> {
        val found = mutableListOf<String>()
        Id3v2Parser.forEachFrame(src) { frameId, payload ->
            when (frameId) {
                // Encoding, three letters of language, a description, then the words.
                "USLT" -> Id3v2Parser.described(payload, 4)?.let { found.add(it.second) }
                "TXXX" ->
                    Id3v2Parser.described(payload, 1)
                        ?.takeIf { it.first.uppercase() in NAMES }
                        ?.let { found.add(it.second) }
            }
        }
        return found
    }

    private fun ape(src: TagSource): List<String> {
        val found = mutableListOf<String>()
        ApeParser.forEachItem(src) { key, value ->
            if (key.uppercase() in NAMES) found.add(value)
        }
        return found
    }
}
