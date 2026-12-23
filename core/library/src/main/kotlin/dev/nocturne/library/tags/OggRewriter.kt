@file:Suppress(
    "MagicNumber",
    "ReturnCount",
    "CyclomaticComplexMethod",
) // byte-level format code: early returns and offsets are the idiom

package dev.nocturne.library.tags

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.security.MessageDigest

/** One Ogg page: the unit that carries a sequence number and a checksum. */
internal class OggPage(
    val flags: Int,
    val granule: Long,
    val serial: Int,
    val sequence: Int,
    val lacing: ByteArray,
    val payload: ByteArray,
) {
    val size: Int get() = HEADER + lacing.size + payload.size

    /** The page as bytes, checksum included. */
    fun bytes(sequenceNumber: Int = sequence): ByteArray {
        val out = ByteArray(size)
        "OggS".toByteArray().copyInto(out)
        out[5] = flags.toByte()
        for (i in 0 until 8) out[6 + i] = (granule shr (8 * i)).toByte()
        putInt(out, 14, serial)
        putInt(out, 18, sequenceNumber)
        out[26] = lacing.size.toByte()
        lacing.copyInto(out, HEADER)
        payload.copyInto(out, HEADER + lacing.size)
        putInt(out, CRC_AT, checksum(out))
        return out
    }

    private fun putInt(
        out: ByteArray,
        at: Int,
        value: Int,
    ) {
        for (i in 0 until 4) out[at + i] = (value shr (8 * i)).toByte()
    }

    companion object {
        const val HEADER = 27
        const val CRC_AT = 22
        private const val POLYNOMIAL = 0x04C11DB7

        private val table =
            IntArray(256) { index ->
                var value = index shl 24
                repeat(8) { value = if (value < 0) (value shl 1) xor POLYNOMIAL else value shl 1 }
                value
            }

        /** Ogg's CRC-32: unreflected, zero start, computed with the CRC field zero. */
        fun checksum(page: ByteArray): Int {
            var crc = 0
            for (i in page.indices) {
                val byte = if (i in CRC_AT until CRC_AT + 4) 0 else page[i].toInt() and 0xFF
                crc = (crc shl 8) xor table[(crc ushr 24) xor byte]
            }
            return crc
        }

        fun read(
            source: TagSource,
            at: Long,
        ): OggPage? {
            if (at + HEADER > source.length) return null
            val header = source.read(at, HEADER)
            if (String(header, 0, 4, Charsets.ISO_8859_1) != "OggS" || header[4].toInt() != 0) return null
            val segments = header[26].toInt() and 0xFF
            if (at + HEADER + segments > source.length) return null
            val lacing = source.read(at + HEADER, segments)
            val length = lacing.sumOf { it.toInt() and 0xFF }
            if (at + HEADER + segments + length > source.length) return null

            fun int(from: Int): Int {
                var value = 0
                for (i in 3 downTo 0) value = (value shl 8) or (header[from + i].toInt() and 0xFF)
                return value
            }
            val granule = (int(10).toLong() shl 32) or (int(6).toLong() and 0xFFFFFFFFL)
            val payload = source.read(at + HEADER + segments, length)
            return OggPage(header[5].toInt(), granule, int(14), int(18), lacing, payload)
        }
    }
}

/**
 * Ogg Opus and Vorbis. The comment packet is replaced and the header pages
 * laid out again; audio pages keep their contents and are only renumbered.
 */
internal object OggRewriter : TagRewriter {
    private class Headers(
        val first: OggPage,
        val packets: List<ByteArray>,
        val pages: Int,
        val end: Long,
    )

    override fun rewrite(
        source: TagSource,
        out: OutputStream,
        stars: Int,
    ): Boolean {
        val headers = headers(source) ?: return false
        val comment = headers.packets[1]
        val prefix = if (comment.startsWith("OpusTags")) 8 else 7
        val edited = commentsWithRating(comment.copyOfRange(prefix, comment.size), stars) ?: return false
        val packets = listOf(comment.copyOfRange(0, prefix) + edited) + headers.packets.drop(2)
        val pages = paginate(packets, headers.first.serial)

        out.write(headers.first.bytes())
        for (page in pages) out.write(page.bytes())
        val shift = 1 + pages.size - headers.pages
        var at = headers.end
        while (at < source.length) {
            val page = OggPage.read(source, at) ?: return false
            // A second stream in the file would have numbering of its own.
            if (page.serial != headers.first.serial) return false
            out.write(page.bytes(page.sequence + shift))
            at += page.size
        }
        return true
    }

    override fun audioDigest(source: TagSource): ByteArray? {
        var at = headers(source)?.end ?: return null
        val digest = MessageDigest.getInstance("SHA-256")
        while (at < source.length) {
            val page = OggPage.read(source, at) ?: return null
            digest.update(page.flags.toByte())
            digest.update(page.granule.toString().toByteArray())
            digest.update(page.lacing)
            digest.update(page.payload)
            at += page.size
        }
        return digest.digest()
    }

    /** The identification, comment and (Vorbis) setup packets, which must end on a page boundary. */
    private fun headers(source: TagSource): Headers? {
        val first = OggPage.read(source, 0) ?: return null
        val wanted =
            when {
                first.payload.startsWith("OpusHead") -> 2
                first.payload.startsWith("\u0001vorbis") -> 3
                else -> return null
            }
        val packets = ArrayList<ByteArray>()
        val packet = ByteArrayOutputStream()
        var at = 0L
        var pages = 0
        while (packets.size < wanted) {
            val page = OggPage.read(source, at) ?: return null
            if (page.serial != first.serial) return null
            var from = 0
            for (lace in page.lacing) {
                val size = lace.toInt() and 0xFF
                packet.write(page.payload, from, size)
                from += size
                if (size < 255) {
                    packets.add(packet.toByteArray())
                    packet.reset()
                }
            }
            at += page.size
            pages++
            // The identification packet has the first page to itself.
            if (pages == 1 && packets.size != 1) return null
        }
        val cleanEnd = packets.size == wanted && packet.size() == 0
        val comment = packets.getOrNull(1) ?: return null
        val isComment = comment.startsWith("OpusTags") || comment.startsWith("\u0003vorbis")
        return if (cleanEnd && isComment) Headers(first, packets, pages, at) else null
    }

    /** Lays [packets] out from page 1, up to 255 segments a page. */
    private fun paginate(
        packets: List<ByteArray>,
        serial: Int,
    ): List<OggPage> {
        class Segment(val packet: ByteArray, val from: Int, val size: Int)

        val segments =
            packets.flatMap { packet ->
                (0..packet.size / 255).map { Segment(packet, it * 255, minOf(255, packet.size - it * 255)) }
            }
        var continued = false
        return segments.chunked(255).mapIndexed { index, group ->
            val payload = ByteArrayOutputStream()
            for (segment in group) payload.write(segment.packet, segment.from, segment.size)
            val lacing = ByteArray(group.size) { group[it].size.toByte() }
            // A page on which no packet ends has no position to report.
            val granule = if (group.any { it.size < 255 }) 0L else -1L
            val flags = if (continued) 1 else 0
            continued = group.last().size == 255
            OggPage(flags, granule, serial, index + 1, lacing, payload.toByteArray())
        }
    }

    private fun ByteArray.startsWith(text: String): Boolean {
        return size >= text.length && text.indices.all { this[it] == text[it].code.toByte() }
    }
}
