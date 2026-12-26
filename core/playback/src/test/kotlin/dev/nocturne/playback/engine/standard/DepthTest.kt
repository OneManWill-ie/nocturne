package dev.nocturne.playback.engine.standard

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class DepthTest {
    /** "fLaC", a block header and a STREAMINFO saying 44.1 kHz stereo at [bits]. */
    private fun streamInfo(bits: Int): ByteArray {
        val packed = (44_100L shl 44) or (1L shl 41) or ((bits - 1L) shl 36) or 1_000L
        return ByteBuffer.allocate(42).apply {
            put("fLaC".toByteArray())
            putLong(18, packed)
        }.array()
    }

    private fun flac(bits: Int) = exceeds16Bits(MimeTypes.AUDIO_FLAC, C.ENCODING_INVALID, listOf(streamInfo(bits)))

    @Test
    fun onlyFlacAbove16BitsAsksForMore() {
        assertFalse(flac(16))
        assertTrue(flac(20))
        assertTrue(flac(24))
        assertFalse(exceeds16Bits(MimeTypes.AUDIO_FLAC, C.ENCODING_INVALID, emptyList()))
        assertFalse(exceeds16Bits(MimeTypes.AUDIO_FLAC, C.ENCODING_INVALID, listOf(ByteArray(4))))
    }

    @Test
    fun rawSoundGoesByItsEncoding() {
        assertFalse(exceeds16Bits(MimeTypes.AUDIO_RAW, C.ENCODING_PCM_16BIT, emptyList()))
        assertTrue(exceeds16Bits(MimeTypes.AUDIO_RAW, C.ENCODING_PCM_24BIT, emptyList()))
        assertTrue(exceeds16Bits(MimeTypes.AUDIO_RAW, C.ENCODING_PCM_FLOAT, emptyList()))
    }

    @Test
    fun lossyFilesStay16Bit() {
        for (lossy in listOf(MimeTypes.AUDIO_MPEG, MimeTypes.AUDIO_AAC, MimeTypes.AUDIO_VORBIS, MimeTypes.AUDIO_OPUS)) {
            assertFalse(exceeds16Bits(lossy, C.ENCODING_INVALID, emptyList()))
        }
    }
}
