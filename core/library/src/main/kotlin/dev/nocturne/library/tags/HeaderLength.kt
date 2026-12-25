@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

/**
 * A song's length from its own header, for the kinds Android won't measure:
 * AIFF, FLAC inside Ogg, and WavPack.
 */
object HeaderLength {
    private const val MILLIS = 1000L
    private const val WAVPACK_HEAD = 32
    private const val UNKNOWN = 0xFFFFFFFFL

    private val WAVPACK_RATES =
        intArrayOf(
            6000, 8000, 9600, 11025, 12000, 16000, 22050, 24000,
            32000, 44100, 48000, 64000, 88200, 96000, 192000,
        )

    fun millis(src: TagSource): Long? {
        if (src.length < WAVPACK_HEAD) return null
        return when {
            Chunked.isAiff(src) -> aiff(src)
            String(src.read(0, 4), Charsets.ISO_8859_1) == "OggS" -> oggFlac(src)
            String(src.read(0, 4), Charsets.ISO_8859_1) == "wvpk" -> wavPack(src)
            else -> null
        }
    }

    private fun of(
        frames: Long,
        rate: Int,
    ): Long? = if (frames > 0 && rate > 0) frames * MILLIS / rate else null

    private fun aiff(src: TagSource): Long? {
        val chunk = Chunked.chunks(src).firstOrNull { it.id == "COMM" } ?: return null
        val format = AiffFormat.parse(src.read(chunk.at, minOf(chunk.size, 64L).toInt())) ?: return null
        return of(format.frames, format.sampleRate)
    }

    private fun oggFlac(src: TagSource): Long? {
        val fields = OggFlac.streamInfo(src) ?: return null
        // A file written as a stream leaves the count at zero: the last page knows.
        val counted = fields and 0xFFFFFFFFFL
        val frames = if (counted > 0) counted else OggPage.read(src, 0)?.let { OggLength.lastGranule(src, it.serial) }
        return of(frames ?: 0L, (fields ushr 44).toInt())
    }

    private fun wavPack(src: TagSource): Long? {
        val head = src.read(0, WAVPACK_HEAD)
        val frames = Chunked.le(head, 12, 4)
        val rate = WAVPACK_RATES.getOrNull(((Chunked.le(head, 24, 4) ushr 23) and 0xF).toInt()) ?: return null
        return if (frames == UNKNOWN) null else of(frames, rate)
    }
}

/** FLAC inside Ogg, whose first packet carries the stream's own header. */
internal object OggFlac {
    private const val PAGE_HEADER = 27

    /** Where STREAMINFO starts in that packet. */
    private const val INFO_AT = 17
    private const val INFO_SIZE = 34

    /** Twenty bits of rate, three of channels, five of depth less one, then thirty-six of sample count. */
    fun streamInfo(src: TagSource): Long? {
        if (src.length < PAGE_HEADER) return null
        val start = PAGE_HEADER + (src.read(PAGE_HEADER - 1L, 1)[0].toInt() and 0xFF)
        if (start + INFO_AT + INFO_SIZE > src.length) return null
        val packet = src.read(start.toLong(), INFO_AT + INFO_SIZE)
        if (packet[0].toInt() != 0x7F || String(packet, 1, 4, Charsets.ISO_8859_1) != "FLAC") return null
        return Chunked.be(packet, INFO_AT + 10, 8)
    }
}
