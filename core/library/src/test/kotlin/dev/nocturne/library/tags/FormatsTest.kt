package dev.nocturne.library.tags

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

/** The containers and tag packings added when every format was checked. */
class FormatsTest {
    private val picture = byteArrayOf(-119, 80, 78, 71, -1, 0, 7, -1, -32, 9)

    private fun source(bytes: ByteArray) = ByteArrayTagSource(bytes)

    private fun ascii(text: String) = text.toByteArray(Charsets.ISO_8859_1)

    private fun be(
        value: Int,
        size: Int = 4,
    ) = ByteArray(size) { (value ushr (8 * (size - 1 - it))).toByte() }

    private fun le(
        value: Int,
        size: Int = 4,
    ) = ByteArray(size) { (value ushr (8 * it)).toByte() }

    private fun safe(value: Int) = ByteArray(4) { ((value ushr (7 * (3 - it))) and 0x7F).toByte() }

    private fun join(vararg parts: ByteArray) = parts.fold(ByteArray(0)) { all, part -> all + part }

    private fun tag(
        major: Int,
        flags: Int,
        vararg frames: ByteArray,
    ): ByteArray {
        val body = join(*frames)
        return join(ascii("ID3"), byteArrayOf(major.toByte(), 0, flags.toByte()), safe(body.size), body)
    }

    private fun frame(
        major: Int,
        id: String,
        payload: ByteArray,
        format: Int = 0,
    ): ByteArray {
        val size = if (major == 4) safe(payload.size) else be(payload.size)
        return join(ascii(id), size, byteArrayOf(0, format.toByte()), payload)
    }

    private fun text(value: String) = byteArrayOf(3) + value.toByteArray()

    private fun apic(data: ByteArray) = join(byteArrayOf(0), ascii("image/png\u0000"), byteArrayOf(3, 0), data)

    /** A 00 after every FF, as unsynchronisation puts it. */
    private fun unsync(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (byte in data) {
            out.write(byte.toInt())
            if (byte == (-1).toByte()) out.write(0)
        }
        return out.toByteArray()
    }

    @Test
    fun `a picture stored unsynchronised comes out as it went in`() {
        // As Amazon's MP3s have it: the flag on the tag and on the frame, with the true length first.
        val stored = join(safe(apic(picture).size), unsync(apic(picture)))
        val bytes = tag(4, 0x80, frame(4, "TIT2", text("Perfect Liar")), frame(4, "APIC", stored, format = 0x03))
        assertArrayEquals(picture, ArtExtractor.extract(source(bytes)))
        assertEquals("Perfect Liar", TagParser.parse(source(bytes)).title)
    }

    @Test
    fun `a compressed frame is unpacked`() {
        val plain = text("Packed away")
        val deflater =
            Deflater().apply {
                setInput(plain)
                finish()
            }
        val packed = ByteArray(200).let { it.copyOf(deflater.deflate(it)) }
        val bytes = tag(3, 0, frame(3, "TIT2", join(be(plain.size), packed), format = 0x80))
        assertEquals("Packed away", TagParser.parse(source(bytes)).title)
    }

    @Test
    fun `a v2_2 tag reads like any other`() {
        fun old(
            id: String,
            payload: ByteArray,
        ) = join(ascii(id), be(payload.size, 3), payload)

        val body =
            join(
                old("TT2", byteArrayOf(0) + ascii("Old Song")),
                old("TP1", byteArrayOf(0) + ascii("Old Band")),
                old("TCO", byteArrayOf(0) + ascii("(17)")),
                old("PIC", join(byteArrayOf(0), ascii("PNG"), byteArrayOf(3, 0), picture)),
            )
        val bytes = join(ascii("ID3"), byteArrayOf(2, 0, 0), safe(body.size), body)
        val tags = TagParser.parse(source(bytes))
        assertEquals("Old Song", tags.title)
        assertEquals("Old Band", tags.artist)
        assertEquals("Rock", tags.genre)
        assertArrayEquals(picture, ArtExtractor.extract(source(bytes)))
    }

    @Test
    fun `an ID3v1 tag is read when there is nothing else`() {
        fun field(
            value: String,
            size: Int,
        ) = ascii(value).copyOf(size)

        val v1 =
            join(
                ascii("TAG"),
                field("Last Century", 30),
                field("The Byte Band", 30),
                field("Offcuts", 30),
                ascii("1999"),
                field("", 28),
                byteArrayOf(0, 4, 8),
            )
        val tags = TagParser.parse(source(ByteArray(500) + v1))
        assertEquals("Last Century", tags.title)
        assertEquals("The Byte Band", tags.artist)
        assertEquals(1999, tags.year)
        assertEquals(4, tags.trackNumber)
        assertEquals("Jazz", tags.genre)
    }

    private fun chunk(
        id: String,
        body: ByteArray,
        bigEndian: Boolean = false,
    ) = join(ascii(id), if (bigEndian) be(body.size) else le(body.size), body, ByteArray(body.size and 1))

    private fun riff(vararg chunks: ByteArray): ByteArray {
        val body = join(ascii("WAVE"), *chunks)
        return join(ascii("RIFF"), le(body.size), body)
    }

    private fun fmt(
        coding: Int,
        rate: Int,
        bits: Int,
    ) = chunk("fmt ", join(le(coding, 2), le(2, 2), le(rate), le(rate * bits / 4), le(bits / 4, 2), le(bits, 2)))

    private fun info(vararg items: Pair<String, String>) =
        chunk("LIST", join(ascii("INFO"), *items.map { chunk(it.first, ascii(it.second + "\u0000")) }.toTypedArray()))

    @Test
    fun `a wav takes its ID3 chunk first and its INFO text for the rest`() {
        val id3 =
            tag(
                3,
                0,
                frame(3, "TIT2", byteArrayOf(0) + ascii("Secret Santa")),
                frame(3, "TXXX", byteArrayOf(0) + ascii("replaygain_album_gain\u0000-7.27 dB")),
                frame(3, "APIC", apic(picture)),
            )
        val bytes =
            riff(
                fmt(3, 44100, 32),
                chunk("data", ByteArray(33)),
                info("IART" to "Mr Sam", "INAM" to "not this", "IPRD" to "Live"),
                chunk("id3 ", id3),
            )
        val tags = TagParser.parse(source(bytes))
        assertEquals("Secret Santa", tags.title)
        assertEquals("Mr Sam", tags.artist)
        assertEquals("Live", tags.album)
        assertEquals(-7.27, tags.rgAlbumGain!!, 0.001)
        assertArrayEquals(picture, ArtExtractor.extract(source(bytes)))
        assertEquals(listOf("Mr Sam"), AllTags.extract(source(bytes))["ARTIST"])
        assertEquals(Resolution(32, 44100), Resolutions.of(source(bytes)))
    }

    @Test
    fun `a wav with only INFO text is still named`() {
        val bytes = riff(fmt(1, 48000, 24), info("INAM" to "Plain", "IART" to "Someone", "ITRK" to "7"))
        val tags = TagParser.parse(source(bytes))
        assertEquals("Plain", tags.title)
        assertEquals("Someone", tags.artist)
        assertEquals(7, tags.trackNumber)
    }

    @Test
    fun `an aiff gives its name, its ID3 chunk and its sample rate`() {
        // 96 kHz as the 80-bit float AIFF uses.
        val rate = byteArrayOf(0x40, 0x0F, -69, -128, 0, 0, 0, 0, 0, 0)
        val comm = chunk("COMM", join(be(2, 2), be(10), be(24, 2), rate), bigEndian = true)
        val id3 = tag(3, 0, frame(3, "TPE1", byteArrayOf(0) + ascii("Aiff Band")))
        val body = join(ascii("AIFF"), comm, chunk("NAME", ascii("Big Endian"), true), chunk("ID3 ", id3, true))
        val bytes = join(ascii("FORM"), be(body.size), body)
        val tags = TagParser.parse(source(bytes))
        assertEquals("Big Endian", tags.title)
        assertEquals("Aiff Band", tags.artist)
        assertEquals(Resolution(24, 96000), Resolutions.of(source(bytes)))
    }

    @Test
    fun `a FLAC with an ID3 tag stuck on the front is read as FLAC`() {
        val front = tag(3, 0, frame(3, "TIT2", byteArrayOf(0) + ascii("wrong")))
        val bytes = front + Fixtures.flac(listOf("TITLE" to "right", "ARTIST" to "Flac Band"))
        assertEquals("right", TagParser.parse(source(bytes)).title)
        assertEquals(listOf("Flac Band"), AllTags.extract(source(bytes))["ARTIST"])
    }

    @Test
    fun `FLAC inside Ogg has its comments read`() {
        fun page(packet: ByteArray) = join(ascii("OggS"), ByteArray(22), byteArrayOf(1, packet.size.toByte()), packet)

        val comments = Fixtures.vorbisComments(listOf("TITLE" to "Wrapped"))
        val bytes =
            page(join(byteArrayOf(0x7F), ascii("FLAC"), ByteArray(20))) +
                page(join(byteArrayOf(0x04), be(comments.size, 3), comments))
        assertEquals("Wrapped", TagParser.parse(source(bytes)).title)
    }

    private fun box(
        type: String,
        vararg parts: ByteArray,
    ): ByteArray {
        val body = join(*parts)
        return join(be(body.size + 8), ascii(type), body)
    }

    private fun mp4(vararg tracks: ByteArray) = box("ftyp", ascii("M4A ")) + box("moov", *tracks)

    private fun track(
        handler: String,
        vararg descriptions: ByteArray,
    ) = box(
        "trak",
        box(
            "mdia",
            box("hdlr", ByteArray(8), ascii(handler), ByteArray(13)),
            box("minf", box("stbl", box("stsd", ByteArray(4), be(1), *descriptions))),
        ),
    )

    @Test
    fun `an Apple Lossless m4a gives its bit depth and rate`() {
        val config = join(be(4096), byteArrayOf(0, 24, 40, 10, 14, 2, 0, -1), be(0), be(0), be(96000))
        val entry = box("alac", ByteArray(28), box("alac", ByteArray(4), config))
        val bytes = mp4(track("soun", entry))
        assertEquals(Resolution(24, 96000), Resolutions.of(source(bytes)))
        assertArrayEquals(config, Mp4Parser.alacConfig(source(bytes)))
        assertNull(Resolutions.of(source(mp4(track("soun", box("mp4a", ByteArray(28)))))))
    }

    @Test
    fun `an mp4 with a picture track is a video`() {
        assertEquals(true, Mp4Parser.hasVideo(source(mp4(track("soun"), track("vide")))))
        assertEquals(false, Mp4Parser.hasVideo(source(mp4(track("soun")))))
    }

    @Test
    fun `lengths Android won't measure come from the header`() {
        val rate = byteArrayOf(0x40, 0x0E, -84, 0x44, 0, 0, 0, 0, 0, 0)
        val comm = chunk("COMM", join(be(2, 2), be(88200), be(16, 2), rate), bigEndian = true)
        val body = join(ascii("AIFF"), comm, ByteArray(40))
        assertEquals(2000L, HeaderLength.millis(source(join(ascii("FORM"), be(body.size), body))))

        // 48 kHz in the top twenty bits, 144000 samples in the bottom thirty-six.
        val fields = (48_000L shl 44) or (1L shl 41) or (15L shl 36) or 144_000L
        val info = ByteArray(34).also { ByteArray(8) { i -> (fields ushr (8 * (7 - i))).toByte() }.copyInto(it, 10) }
        val packet = join(byteArrayOf(0x7F), ascii("FLAC"), byteArrayOf(1, 0, 0, 1), ascii("fLaC"), ByteArray(4), info)
        val ogg = join(ascii("OggS"), ByteArray(22), byteArrayOf(1, packet.size.toByte()), packet)
        assertEquals(3000L, HeaderLength.millis(source(ogg)))

        // Rate number 9 is 44.1 kHz.
        val wavpack = join(ascii("wvpk"), ByteArray(8), le(110250), ByteArray(8), le(9 shl 23), ByteArray(4))
        assertEquals(2500L, HeaderLength.millis(source(wavpack)))
        assertNull(HeaderLength.millis(source(ByteArray(64))))
    }

    @Test
    fun `genre numbers are named and words left alone`() {
        assertEquals("Rock", Genres.named("17"))
        assertEquals("Eurobeat", Genres.named("(17)Eurobeat"))
        assertEquals("8-bit", Genres.named("8-bit"))
        assertEquals("999", Genres.named("999"))
    }
}
