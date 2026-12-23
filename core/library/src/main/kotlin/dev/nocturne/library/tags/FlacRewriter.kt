@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code; every refusal is an early return

package dev.nocturne.library.tags

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/** FLAC: the comment block is replaced, and padding absorbs the difference so audio need not move. */
internal object FlacRewriter : TagRewriter {
    private const val PADDING = 1
    private const val COMMENT = 4
    private const val HEADER = 4
    private const val NEW_PADDING = 4096
    private const val MAX_BLOCK = 0xFFFFFF

    private class Block(val type: Int, val data: ByteArray)

    private class Metadata(val blocks: List<Block>, val audioStart: Long)

    override fun rewrite(
        source: TagSource,
        out: OutputStream,
        stars: Int,
    ): Boolean {
        val metadata = metadata(source) ?: return false
        val blocks = metadata.blocks.filter { it.type != PADDING }.toMutableList()
        val at = blocks.indexOfFirst { it.type == COMMENT }
        val old = if (at >= 0) blocks[at].data else emptyComments()
        val edited = Block(COMMENT, commentsWithRating(old, stars) ?: return false)
        if (edited.data.size > MAX_BLOCK) return false
        if (at >= 0) blocks[at] = edited else blocks.add(minOf(1, blocks.size), edited)

        val room = metadata.audioStart - HEADER - blocks.sumOf { HEADER + it.data.size }
        when {
            room == 0L -> Unit
            room >= HEADER && room - HEADER <= MAX_BLOCK ->
                blocks.add(Block(PADDING, ByteArray((room - HEADER).toInt())))
            else -> blocks.add(Block(PADDING, ByteArray(NEW_PADDING)))
        }

        out.write("fLaC".toByteArray())
        blocks.forEachIndexed { index, block ->
            out.write(block.type or if (index == blocks.lastIndex) 0x80 else 0)
            for (shift in 16 downTo 0 step 8) out.write((block.data.size shr shift) and 0xFF)
            out.write(block.data)
        }
        source.copyTo(out, metadata.audioStart)
        return true
    }

    override fun audioDigest(source: TagSource): ByteArray? = metadata(source)?.let { source.digestFrom(it.audioStart) }

    private fun metadata(source: TagSource): Metadata? {
        if (source.length < HEADER || String(source.read(0, HEADER), Charsets.ISO_8859_1) != "fLaC") return null
        val blocks = ArrayList<Block>()
        var at = HEADER.toLong()
        while (at + HEADER <= source.length) {
            val header = source.read(at, HEADER)
            val size = header.drop(1).fold(0) { total, byte -> (total shl 8) or (byte.toInt() and 0xFF) }
            if (at + HEADER + size > source.length) return null
            blocks.add(Block(header[0].toInt() and 0x7F, source.read(at + HEADER, size)))
            at += HEADER + size
            if (header[0].toInt() and 0x80 != 0) return Metadata(blocks, at)
        }
        return null
    }

    private fun emptyComments(): ByteArray {
        val vendor = "Nocturne".toByteArray()
        return ByteArrayOutputStream().apply {
            write(vendor.size)
            write(ByteArray(3))
            write(vendor)
            write(ByteArray(4))
        }.toByteArray()
    }
}
