@file:Suppress("MagicNumber") // container signature sniffing offsets

package dev.nocturne.library.tags

/**
 * Format dispatcher: sniffs the container signature and delegates.
 * Unknown formats (wav/unsupported) yield empty tags.
 */
object TagParser {
    fun parse(src: TagSource): ParsedTags {
        if (src.length < 8L) return ParsedTags()
        val head = src.read(0, 8)
        return when {
            String(head, 0, 3, Charsets.ISO_8859_1) == "ID3" -> Id3v2Parser.parse(src)
            String(head, 0, 4, Charsets.ISO_8859_1) == "fLaC" -> FlacParser.parse(src)
            String(head, 0, 4, Charsets.ISO_8859_1) == "OggS" -> OggParser.parse(src)
            String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> Mp4Parser.parse(src)
            else -> ApeParser.parse(src) // sniffs the APETAGEX footer itself
        }
    }
}
