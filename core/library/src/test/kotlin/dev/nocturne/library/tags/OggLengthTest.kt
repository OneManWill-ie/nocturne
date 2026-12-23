package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OggLengthTest {
    private fun page(
        payload: ByteArray,
        sequence: Int,
        granule: Long,
        serial: Int = 5,
    ) = OggPage(0, granule, serial, sequence, byteArrayOf(payload.size.toByte()), payload).bytes()

    private val opusHead = "OpusHead".toByteArray() + byteArrayOf(1, 2, 0x38, 1) + ByteArray(7)

    private fun length(vararg pages: ByteArray) = OggLength.read(ByteArrayTagSource(pages.reduce(ByteArray::plus)))

    @Test
    fun opusLengthIsTheLastPositionLessThePreSkip() {
        // "OggS" inside the audio must not be taken for a page.
        val audio = "xxOggS".toByteArray() + ByteArray(60)
        val result = length(page(opusHead, 0, 0), page(ByteArray(50), 1, 48_000), page(audio, 2, 96_312))!!
        assertEquals(312, result.preSkip)
        assertEquals(96_000L, result.frames)
    }

    @Test
    fun vorbisLengthIsTheLastPosition() {
        val head = byteArrayOf(1) + "vorbis".toByteArray() + ByteArray(23)
        assertEquals(44_100L, length(page(head, 0, 0), page(ByteArray(9), 1, 44_100))!!.frames)
    }

    @Test
    fun anythingElseHasNoLength() {
        assertNull(length(ByteArray(100)))
        assertNull(length(page(opusHead, 0, 0), page(ByteArray(9), 1, 9_000, serial = 6)))
    }
}
