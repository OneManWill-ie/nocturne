package dev.nocturne.library.tags

import java.io.ByteArrayOutputStream

/**
 * Byte-level fixture builders for the golden tag tests. Each builder
 * produces the same structures the parsers read — if both sides agree,
 * the format understanding is proven (our own crafted corpus, per M1).
 */
object Fixtures {
    // -- shared helpers -----------------------------------------------------------

    private fun String.iso(): ByteArray = toByteArray(Charsets.ISO_8859_1)

    private fun String.utf8(): ByteArray = toByteArray(Charsets.UTF_8)

    fun u32Be(v: Int): ByteArray =
        byteArrayOf(
            ((v ushr 24) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            (v and 0xFF).toByte(),
        )

    fun u24Be(v: Int): ByteArray =
        byteArrayOf(
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            (v and 0xFF).toByte(),
        )

    fun u32Le(v: Int): ByteArray = u32Be(v).reversedArray()

    // -- ID3v2 ----------------------------------------------------------------------

    object Id3 {
        private fun syncsafe(v: Int): ByteArray =
            byteArrayOf(
                ((v ushr 21) and 0x7F).toByte(),
                ((v ushr 14) and 0x7F).toByte(),
                ((v ushr 7) and 0x7F).toByte(),
                (v and 0x7F).toByte(),
            )

        private fun frame(
            id: String,
            body: ByteArray,
            version: Int,
        ): ByteArray {
            val sizeField = if (version == 4) syncsafe(body.size) else u32Be(body.size)
            return id.iso() + sizeField + byteArrayOf(0, 0) + body
        }

        fun textFrame(
            id: String,
            text: String,
            version: Int = 3,
            encoding: Int = 0,
        ): ByteArray {
            val textBytes = if (encoding == 3) text.utf8() else text.iso()
            return frame(id, byteArrayOf(encoding.toByte()) + textBytes, version)
        }

        fun txxxFrame(
            desc: String,
            value: String,
            version: Int = 3,
            encoding: Int = 0,
        ): ByteArray {
            val valueBytes = if (encoding == 3) value.utf8() else value.iso()
            val body = byteArrayOf(encoding.toByte()) + desc.iso() + byteArrayOf(0) + valueBytes
            return frame("TXXX", body, version)
        }

        fun popmFrame(
            email: String,
            rating: Int,
            version: Int = 3,
        ): ByteArray = frame("POPM", email.iso() + byteArrayOf(0, rating.toByte()), version)

        fun tag(
            frames: List<ByteArray>,
            version: Int = 3,
        ): ByteArray {
            val body = frames.fold(ByteArray(0)) { acc, f -> acc + f }
            val header = ByteArray(10)
            "ID3".iso().copyInto(header, 0)
            header[3] = version.toByte()
            header[4] = 0
            header[5] = 0
            syncsafe(body.size).copyInto(header, 6)
            return header + body
        }
    }

    // -- Vorbis comments (shared by FLAC + Ogg) -----------------------------------

    fun vorbisComments(
        entries: List<Pair<String, String>>,
        vendor: String = "nocturne-test",
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val vendorBytes = vendor.utf8()
        out.write(u32Le(vendorBytes.size))
        out.write(vendorBytes)
        out.write(u32Le(entries.size))
        for ((k, v) in entries) {
            val entry = (k + "=" + v).utf8()
            out.write(u32Le(entry.size))
            out.write(entry)
        }
        return out.toByteArray()
    }

    fun flac(entries: List<Pair<String, String>>): ByteArray {
        val comments = vorbisComments(entries)
        return "fLaC".iso() + byteArrayOf((0x80 or 4).toByte()) + u24Be(comments.size) + comments
    }

    fun oggOpus(entries: List<Pair<String, String>>): ByteArray {
        val payload = "OpusTags".iso() + vorbisComments(entries)
        val page = ByteArray(27) + byteArrayOf(payload.size.toByte()) + payload
        "OggS".iso().copyInto(page, 0)
        page[4] = 0 // stream structure version
        page[5] = 0 // header type: first page
        page[26] = 1 // page_segments: one lacing value (the byte at index 27)
        return page
    }

    /** As [oggOpus], behind the OpusHead page that carries the output gain (1/256 dB). */
    fun oggOpus(
        entries: List<Pair<String, String>>,
        headerGain: Int,
    ): ByteArray {
        val head =
            "OpusHead".iso() + byteArrayOf(1, 2, 0, 0) + u32Le(48_000) +
                byteArrayOf(headerGain.toByte(), (headerGain shr 8).toByte(), 0)
        val page = ByteArray(27) + byteArrayOf(head.size.toByte()) + head
        "OggS".iso().copyInto(page, 0)
        page[26] = 1
        return page + oggOpus(entries)
    }

    // -- MP4 ------------------------------------------------------------------------

    object Mp4 {
        fun box(
            type: String,
            payload: ByteArray,
        ): ByteArray = u32Be(payload.size + 8) + type.iso() + payload

        fun dataBox(
            typeFlags: Int,
            value: ByteArray,
        ): ByteArray = box("data", u32Be(typeFlags) + u32Be(0) + value)

        fun textItem(
            type: String,
            text: String,
        ): ByteArray = box(type, dataBox(1, text.utf8()))

        fun trkn(
            track: Int,
            total: Int,
        ): ByteArray =
            box(
                "trkn",
                dataBox(
                    0,
                    byteArrayOf(
                        0,
                        0,
                        (track ushr 8).toByte(),
                        track.toByte(),
                        (total ushr 8).toByte(),
                        total.toByte(),
                        0,
                        0,
                    ),
                ),
            )

        fun disk(
            disc: Int,
            total: Int,
        ): ByteArray =
            box(
                "disk",
                dataBox(
                    0,
                    byteArrayOf(
                        0,
                        0,
                        (disc ushr 8).toByte(),
                        disc.toByte(),
                        (total ushr 8).toByte(),
                        total.toByte(),
                    ),
                ),
            )

        fun rating(value: Int): ByteArray = box("rtng", dataBox(0, byteArrayOf(value.toByte())))

        fun freeform(
            name: String,
            value: String,
        ): ByteArray =
            box(
                "----",
                box("mean", byteArrayOf(0, 0, 0, 0) + "com.apple.iTunes".iso()) +
                    box("name", byteArrayOf(0, 0, 0, 0) + name.iso()) +
                    dataBox(1, value.utf8()),
            )

        fun file(items: List<ByteArray>): ByteArray {
            val ilst = box("ilst", items.fold(ByteArray(0)) { acc, i -> acc + i })
            val meta = box("meta", byteArrayOf(0, 0, 0, 0) + ilst)
            val udta = box("udta", meta)
            val moov = box("moov", udta)
            return box("ftyp", "M4A ".iso() + u32Be(0)) + moov
        }
    }

    // -- APEv2 ----------------------------------------------------------------------

    fun ape(entries: List<Pair<String, String>>): ByteArray {
        val items =
            entries.fold(ByteArray(0)) { acc, (k, v) ->
                val value = v.utf8()
                acc + u32Le(value.size) + u32Le(0) + k.iso() + byteArrayOf(0) + value
            }
        val footer =
            "APETAGEX".iso() + u32Le(2000) + u32Le(items.size + 32) +
                u32Le(entries.size) + u32Le(0) + ByteArray(8)
        return items + footer
    }
}
