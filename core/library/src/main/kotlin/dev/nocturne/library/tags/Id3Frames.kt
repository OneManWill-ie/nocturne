@file:Suppress("MagicNumber", "ReturnCount") // byte-level format code

package dev.nocturne.library.tags

import java.io.ByteArrayOutputStream
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * How ID3v2 packs a frame: the three-letter frames of v2.2, v2.3's and v2.4's
 * format flags, and unsynchronisation (a 00 slipped in after every FF).
 */
internal object Id3Frames {
    /** v2.3 format flags. */
    private const val PACKED_3 = 0x80
    private const val LOCKED_3 = 0x40
    private const val GROUPED_3 = 0x20

    /** v2.4 format flags. */
    private const val GROUPED_4 = 0x40
    private const val PACKED_4 = 0x08
    private const val LOCKED_4 = 0x04
    private const val UNSYNCED_4 = 0x02
    private const val SIZED_4 = 0x01

    private const val LARGEST = 32 * 1024 * 1024
    private const val CHUNK = 8192

    /** v2.2 frame names, as their v2.3 equivalents. */
    private val OLD_NAMES =
        mapOf(
            "TT1" to "TIT1",
            "TT2" to "TIT2",
            "TT3" to "TIT3",
            "TP1" to "TPE1",
            "TP2" to "TPE2",
            "TP3" to "TPE3",
            "TP4" to "TPE4",
            "TAL" to "TALB",
            "TRK" to "TRCK",
            "TPA" to "TPOS",
            "TYE" to "TYER",
            "TCO" to "TCON",
            "TCM" to "TCOM",
            "TXT" to "TEXT",
            "TPB" to "TPUB",
            "TBP" to "TBPM",
            "TRC" to "TSRC",
            "TLA" to "TLAN",
            "TCP" to "TCMP",
            "TXX" to "TXXX",
            "COM" to "COMM",
            "ULT" to "USLT",
            "POP" to "POPM",
            "UFI" to "UFID",
            "PIC" to "APIC",
        )

    fun newName(old: String): String = OLD_NAMES[old] ?: old

    /** A v2.2 picture (three letters of format, no MIME type), laid out as APIC is. */
    fun picture(payload: ByteArray): ByteArray {
        if (payload.size < 5) return ByteArray(0)
        val mime = if (String(payload, 1, 3, Charsets.ISO_8859_1) == "PNG") "image/png" else "image/jpeg"
        return byteArrayOf(payload[0]) + mime.toByteArray() + byteArrayOf(0) + payload.copyOfRange(4, payload.size)
    }

    /** The frame's content with its packing undone; null if it can't be (encrypted, or damaged). */
    fun unpack(
        major: Int,
        flags: Int,
        payload: ByteArray,
        wholeTagUnsynced: Boolean,
    ): ByteArray? =
        when (major) {
            3 -> unpack3(flags, payload)
            4 -> unpack4(flags, payload, wholeTagUnsynced)
            else -> payload
        }

    private fun unpack3(
        flags: Int,
        payload: ByteArray,
    ): ByteArray? {
        if (flags and LOCKED_3 != 0) return null
        // The unpacked size comes first, then the group.
        val skip = (if (flags and PACKED_3 != 0) 4 else 0) + (if (flags and GROUPED_3 != 0) 1 else 0)
        if (skip > payload.size) return null
        val body = payload.copyOfRange(skip, payload.size)
        return if (flags and PACKED_3 != 0) inflate(body) else body
    }

    private fun unpack4(
        flags: Int,
        payload: ByteArray,
        wholeTagUnsynced: Boolean,
    ): ByteArray? {
        if (flags and LOCKED_4 != 0) return null
        // The group comes first, then the unpacked size.
        val skip = (if (flags and GROUPED_4 != 0) 1 else 0) + (if (flags and SIZED_4 != 0) 4 else 0)
        if (skip > payload.size) return null
        var body = payload.copyOfRange(skip, payload.size)
        if (flags and UNSYNCED_4 != 0 || wholeTagUnsynced) body = deunsync(body)
        return if (flags and PACKED_4 != 0) inflate(body) else body
    }

    /** FF 00 -> FF. */
    fun deunsync(raw: ByteArray): ByteArray {
        val out = ByteArray(raw.size)
        var o = 0
        var i = 0
        while (i < raw.size) {
            out[o++] = raw[i]
            if (raw[i].toInt() and 0xFF == 0xFF && i + 1 < raw.size && raw[i + 1].toInt() == 0) i++
            i++
        }
        return out.copyOf(o)
    }

    private fun inflate(packed: ByteArray): ByteArray? {
        val inflater = Inflater()
        return try {
            inflater.setInput(packed)
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(CHUNK)
            while (!inflater.finished() && out.size() <= LARGEST) {
                val got = inflater.inflate(chunk)
                if (got == 0) break
                out.write(chunk, 0, got)
            }
            out.toByteArray().takeIf { inflater.finished() }
        } catch (ignored: DataFormatException) {
            null
        } finally {
            inflater.end()
        }
    }
}
