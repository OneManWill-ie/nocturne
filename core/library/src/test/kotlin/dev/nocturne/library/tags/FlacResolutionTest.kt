package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlacResolutionTest {
    /** A file that is only its stream header, written as the format lays it out. */
    private fun flac(
        rate: Int,
        bits: Int,
        channels: Int = 2,
    ): TagSource {
        val info = ByteArray(34)
        val packed = (rate.toLong() shl 44) or ((channels - 1L) shl 41) or ((bits - 1L) shl 36)
        for (i in 0 until 8) info[10 + i] = (packed shr (56 - 8 * i)).toByte()
        val header = byteArrayOf(0x80.toByte(), 0, 0, 34)
        return ByteArrayTagSource("fLaC".toByteArray() + header + info)
    }

    @Test
    fun readsDepthAndRate() {
        assertEquals(Resolution(16, 44_100), FlacParser.resolution(flac(44_100, 16)))
        assertEquals(Resolution(24, 96_000), FlacParser.resolution(flac(96_000, 24, channels = 6)))
        assertEquals(Resolution(32, 192_000), FlacParser.resolution(flac(192_000, 32)))
    }

    @Test
    fun saysItTheUsualWay() {
        assertEquals("16-bit / 44.1 kHz", Resolution(16, 44_100).label)
        assertEquals("24-bit / 96 kHz", Resolution(24, 96_000).label)
        assertEquals("16-bit / 22.05 kHz", Resolution(16, 22_050).label)
        assertEquals("24-bit / 100 kHz", Resolution(24, 100_000).label)
    }

    @Test
    fun anythingElseHasNone() {
        assertNull(FlacParser.resolution(ByteArrayTagSource("OggS".toByteArray() + ByteArray(60))))
        assertNull(FlacParser.resolution(ByteArrayTagSource(ByteArray(2))))
    }
}
