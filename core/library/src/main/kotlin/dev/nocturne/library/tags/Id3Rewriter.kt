@file:Suppress(
    "MagicNumber",
    "ReturnCount",
    "CyclomaticComplexMethod",
    "TooManyFunctions",
) // byte-level format code: early returns and offsets are the idiom

package dev.nocturne.library.tags

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * ID3v2.3/2.4: the POPM frames get the new rating (one is added if there are
 * none); every other frame is copied byte for byte. Tags using features that
 * would need re-encoding (unsynchronisation, extended header, footer) are
 * left alone.
 */
internal object Id3Rewriter : TagRewriter {
    private const val HEADER = 10
    private const val UNSUPPORTED_FLAGS = 0xD0
    private const val NEW_PADDING = 1024
    private const val UTF16: Byte = 1
    private const val UTF8: Byte = 3

    /** Owner string for a frame we create, as other desktop players write it. */
    private const val EMAIL = "no@email"

    private class Tag(val major: Int, val revision: Int, val flags: Int, val frames: List<ByteArray>, val end: Long)

    override fun rewrite(
        source: TagSource,
        out: OutputStream,
        edit: TagEdit,
    ): Boolean {
        val tag = if (hasTag(source)) tag(source) ?: return false else null
        val major = tag?.major ?: 3
        val old = tag?.frames.orEmpty()
        val frames =
            when (edit) {
                is TagEdit.Rate -> rated(old, major, edit.stars) ?: return false
                is TagEdit.Add -> old + userText(major, edit.name, edit.value)
                is TagEdit.Lyrics -> Id3Lyrics.set(old, major, edit.name, edit.text) ?: return false
            }

        val body = ByteArrayOutputStream().apply { frames.forEach(::write) }.toByteArray()
        val room = tag?.let { it.end - HEADER } ?: 0L
        val size = if (body.size <= room) room.toInt() else body.size + NEW_PADDING
        out.write("ID3".toByteArray())
        out.write(major)
        out.write(tag?.revision ?: 0)
        out.write(tag?.flags ?: 0)
        out.write(syncsafe(size))
        out.write(body)
        out.write(ByteArray(size - body.size))
        source.copyTo(out, tag?.end ?: 0L)
        return true
    }

    /** [frames] with every POPM given [stars], one being added if there is none. */
    private fun rated(
        frames: List<ByteArray>,
        major: Int,
        stars: Int,
    ): List<ByteArray>? {
        val done = frames.map { if (isPopm(it)) rerated(it, stars) ?: return null else it }
        return if (frames.none(::isPopm) && stars > 0) done + popm(major, stars) else done
    }

    /** A TXXX frame: UTF-8 in a v2.4 tag, and UTF-16 in v2.3, which has no UTF-8. */
    fun userText(
        major: Int,
        name: String,
        value: String,
    ): ByteArray {
        val data =
            if (major == 4) {
                byteArrayOf(UTF8) + name.toByteArray() + byteArrayOf(0) + value.toByteArray()
            } else {
                byteArrayOf(UTF16) + utf16(name) + byteArrayOf(0, 0) + utf16(value)
            }
        return frame("TXXX", major, data)
    }

    fun frame(
        id: String,
        major: Int,
        data: ByteArray,
    ): ByteArray {
        val size = if (major == 4) syncsafe(data.size) else bigEndian(data.size)
        return id.toByteArray() + size + byteArrayOf(0, 0) + data
    }

    fun utf16(text: String) = byteArrayOf(-1, -2) + text.toByteArray(Charsets.UTF_16LE)

    override fun audioDigest(source: TagSource): ByteArray? {
        if (!hasTag(source)) return source.digestFrom(0)
        return tag(source)?.let { source.digestFrom(it.end) }
    }

    private fun hasTag(source: TagSource): Boolean {
        return source.length >= HEADER && String(source.read(0, 3), Charsets.ISO_8859_1) == "ID3"
    }

    private fun tag(source: TagSource): Tag? {
        val head = source.read(0, HEADER)
        val major = head[3].toInt()
        val flags = head[5].toInt() and 0xFF
        val size = readSyncsafe(head, 6)
        if (major !in 3..4 || flags and UNSUPPORTED_FLAGS != 0 || HEADER + size > source.length) return null

        val body = source.read(HEADER.toLong(), size)
        val frames = ArrayList<ByteArray>()
        var at = 0
        while (at + HEADER <= body.size && body[at].toInt() != 0) {
            val length = if (major == 4) readSyncsafe(body, at + 4) else readInt(body, at + 4)
            if (length < 0 || length > body.size - at - HEADER) return null
            frames.add(body.copyOfRange(at, at + HEADER + length))
            at += HEADER + length
        }
        // Whatever follows the last frame must be padding, or we've lost our place.
        if ((at until body.size).any { body[it].toInt() != 0 }) return null
        return Tag(major, head[4].toInt(), flags, frames, (HEADER + size).toLong())
    }

    private fun isPopm(frame: ByteArray): Boolean = String(frame, 0, 4, Charsets.ISO_8859_1) == "POPM"

    private fun rerated(
        frame: ByteArray,
        stars: Int,
    ): ByteArray? {
        // Compressed or encrypted frames (format flags) can't be patched in place.
        if (frame[9].toInt() != 0) return null
        var at = HEADER
        while (at < frame.size && frame[at].toInt() != 0) at++
        if (at + 1 >= frame.size) return null
        return frame.copyOf().also { it[at + 1] = Ratings.starsToPopm(stars).toByte() }
    }

    private fun popm(
        major: Int,
        stars: Int,
    ): ByteArray {
        val data = EMAIL.toByteArray() + byteArrayOf(0, Ratings.starsToPopm(stars).toByte())
        val size = if (major == 4) syncsafe(data.size) else bigEndian(data.size)
        return "POPM".toByteArray() + size + byteArrayOf(0, 0) + data
    }

    private fun bigEndian(value: Int) = ByteArray(4) { (value shr (8 * (3 - it))).toByte() }

    private fun syncsafe(value: Int) = ByteArray(4) { ((value shr (7 * (3 - it))) and 0x7F).toByte() }

    private fun readSyncsafe(
        bytes: ByteArray,
        at: Int,
    ): Int = (0 until 4).fold(0) { total, i -> (total shl 7) or (bytes[at + i].toInt() and 0x7F) }

    private fun readInt(
        bytes: ByteArray,
        at: Int,
    ): Int = (0 until 4).fold(0) { total, i -> (total shl 8) or (bytes[at + i].toInt() and 0xFF) }
}
