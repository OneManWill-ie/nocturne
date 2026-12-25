@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

import java.util.Base64

/**
 * Embedded cover art: FLAC PICTURE blocks, Ogg/Opus METADATA_BLOCK_PICTURE,
 * ID3 APIC and MP4 covr. Returns the encoded image (JPEG/PNG) as stored; the
 * front cover wins when a file carries several pictures.
 */
object ArtExtractor {
    private const val FRONT_COVER = 3
    private const val FLAC_PICTURE_BLOCK = 6

    private class Picture(val type: Int, val data: ByteArray)

    fun extract(source: TagSource): ByteArray? {
        if (source.length < 8L) return null
        val src = TagParser.tagsIn(source)
        val head = src.read(0, 8)
        return when {
            String(head, 0, 3, Charsets.ISO_8859_1) == "ID3" -> front(id3(src))
            String(head, 0, 4, Charsets.ISO_8859_1) == "fLaC" -> front(flac(src))
            String(head, 0, 4, Charsets.ISO_8859_1) == "OggS" -> front(ogg(src))
            String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> Mp4Parser.cover(src)
            else -> null
        }
    }

    private fun front(pictures: List<Picture>): ByteArray? =
        (pictures.firstOrNull { it.type == FRONT_COVER } ?: pictures.firstOrNull())?.data

    private fun flac(src: TagSource): List<Picture> {
        val pictures = mutableListOf<Picture>()
        var pos = 4L
        var last = false
        while (!last && pos + 4 <= src.length) {
            val header = src.read(pos, 4)
            last = header[0].toInt() and 0x80 != 0
            val size = u24(header, 1)
            if (header[0].toInt() and 0x7F == FLAC_PICTURE_BLOCK && pos + 4 + size <= src.length) {
                pictureBlock(src.read(pos + 4, size))?.let(pictures::add)
            }
            pos += 4 + size
        }
        return pictures
    }

    private fun ogg(src: TagSource): List<Picture> {
        val pictures = mutableListOf<Picture>()
        val comments = OggParser.commentBlock(src) ?: return pictures
        VorbisComments.forEachEntry(comments) { key, value ->
            if (key.equals("METADATA_BLOCK_PICTURE", ignoreCase = true)) {
                val block = runCatching { Base64.getMimeDecoder().decode(value) }.getOrNull()
                block?.let(::pictureBlock)?.let(pictures::add)
            }
        }
        return pictures
    }

    /** FLAC picture structure: type, mime, description, 4 dimensions, data. */
    private fun pictureBlock(block: ByteArray): Picture? {
        val type = u32(block, 0)
        val mimeLength = u32(block, 4)
        if (type < 0 || mimeLength < 0 || mimeLength > block.size) return null
        val descriptionAt = 8 + mimeLength
        val descriptionLength = u32(block, descriptionAt)
        if (descriptionLength < 0 || descriptionLength > block.size) return null
        val lengthAt = descriptionAt + 4 + descriptionLength + 16
        val length = u32(block, lengthAt)
        val start = lengthAt + 4
        if (length <= 0 || length > block.size - start) return null
        return Picture(type, block.copyOfRange(start, start + length))
    }

    private fun id3(src: TagSource): List<Picture> {
        val pictures = mutableListOf<Picture>()
        Id3v2Parser.forEachFrame(src) { frameId, payload ->
            if (frameId == "APIC") apic(payload)?.let(pictures::add)
        }
        return pictures
    }

    /** APIC: encoding, mime NUL, picture type, description (NUL per encoding), data. */
    private fun apic(payload: ByteArray): Picture? {
        if (payload.isEmpty()) return null
        val wide = payload[0].toInt() == 1 || payload[0].toInt() == 2
        var i = 1
        while (i < payload.size && payload[i].toInt() != 0) i++
        i++ // past the mime terminator
        if (i >= payload.size) return null
        val type = payload[i].toInt() and 0xFF
        i++
        val step = if (wide) 2 else 1
        while (i + step <= payload.size && !(payload[i].toInt() == 0 && payload[i + step - 1].toInt() == 0)) i += step
        i += step
        if (i >= payload.size) return null
        return Picture(type, payload.copyOfRange(i, payload.size))
    }

    private fun u24(
        b: ByteArray,
        at: Int,
    ): Int =
        ((b[at].toInt() and 0xFF) shl 16) or
            ((b[at + 1].toInt() and 0xFF) shl 8) or
            (b[at + 2].toInt() and 0xFF)

    private fun u32(
        b: ByteArray,
        at: Int,
    ): Int {
        if (at < 0 || at > b.size - 4) return -1
        return ((b[at].toInt() and 0xFF) shl 24) or u24(b, at + 1)
    }
}
