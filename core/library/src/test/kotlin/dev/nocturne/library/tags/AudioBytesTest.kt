package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer

class AudioBytesTest {
    private fun sound(vararg parts: ByteArray) = AudioBytes.of(ByteArrayTagSource(parts.reduce(ByteArray::plus)))

    private fun text(value: String) = value.toByteArray(Charsets.ISO_8859_1)

    private fun be32(value: Int) = ByteBuffer.allocate(4).putInt(value).array()

    private fun box(
        type: String,
        body: ByteArray,
    ) = be32(body.size + 8) + text(type) + body

    private fun page(
        granule: Long,
        size: Int,
    ): ByteArray {
        val header = ByteArray(27)
        text("OggS").copyInto(header)
        for (i in 0 until 8) header[6 + i] = (granule ushr (8 * i)).toByte()
        header[26] = 1
        return header + size.toByte() + ByteArray(size)
    }

    @Test
    fun anId3TagIsNotSound() {
        // A syncsafe 200: one unit of 128 and 72 over.
        val head = text("ID3") + byteArrayOf(4, 0, 0, 0, 0, 1, 72)

        assertEquals(50L, sound(head, ByteArray(200), ByteArray(50)))
    }

    @Test
    fun flacMetadataBlocksAreNotSound() {
        val info = byteArrayOf(0, 0, 0, 34) + ByteArray(34)
        val picture = byteArrayOf(0x86.toByte(), 0, 1, 0) + ByteArray(256)

        assertEquals(70L, sound(text("fLaC"), info, picture, ByteArray(70)))
    }

    @Test
    fun oggPagesBeforeTheFirstAudioAreNotSound() {
        val audio = page(960, 100)

        assertEquals(audio.size.toLong(), sound(page(0, 19), page(-1, 255), page(0, 200), audio))
    }

    @Test
    fun anMp4CountsItsMediaData() {
        val file = arrayOf(box("ftyp", ByteArray(8)), box("moov", ByteArray(300)), box("mdat", ByteArray(90)))

        assertEquals(90L, sound(file[0], file[1], file[2]))
    }

    @Test
    fun anythingElseCountsWhole() {
        assertEquals(64L, sound(ByteArray(64)))
    }
}
