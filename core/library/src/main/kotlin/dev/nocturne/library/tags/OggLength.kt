@file:Suppress("MagicNumber", "ReturnCount", "LoopWithTooManyJumpStatements") // byte-level format code

package dev.nocturne.library.tags

/**
 * How long an Ogg stream should decode to. The last block usually holds more
 * than that, and Android's decoders hand over all of it, so the player has to
 * cut it off or each song ends in a fragment of junk.
 */
class OggLength(
    /** Frames of real audio, at the decoder's sample rate. */
    val frames: Long,
    /** Opus: frames the decoder discards from the front, which its timestamps don't allow for. */
    val preSkip: Int,
) {
    companion object {
        /** A page is at most about 64 KiB, so this always holds the last whole one. */
        private const val TAIL = 128 * 1024

        /** Null for anything but a single-stream Ogg Opus or Vorbis file. */
        fun read(source: TagSource): OggLength? {
            val first = OggPage.read(source, 0) ?: return null
            val head = String(first.payload, Charsets.ISO_8859_1)
            val preSkip =
                when {
                    head.startsWith("OpusHead") && first.payload.size >= 12 ->
                        (first.payload[10].toInt() and 0xFF) or ((first.payload[11].toInt() and 0xFF) shl 8)
                    head.startsWith("\u0001vorbis") -> 0
                    else -> return null
                }
            val end = lastGranule(source, first.serial) ?: return null
            return if (end > preSkip) OggLength(end - preSkip, preSkip) else null
        }

        /** The position recorded on the last page of the stream on which a packet ends. */
        internal fun lastGranule(
            source: TagSource,
            serial: Int,
        ): Long? {
            val size = minOf(TAIL.toLong(), source.length).toInt()
            val tail = source.read(source.length - size, size)
            val pages = ByteArrayTagSource(tail)
            for (at in size - OggPage.HEADER downTo 0) {
                if (tail[at] != 'O'.code.toByte() || tail[at + 1] != 'g'.code.toByte()) continue
                val page = OggPage.read(pages, at.toLong()) ?: continue
                // The checksum tells a page from the same letters inside the audio.
                if (!page.bytes().contentEquals(tail.copyOfRange(at, at + page.size))) continue
                if (page.serial != serial) return null
                if (page.granule >= 0) return page.granule
            }
            return null
        }
    }
}
