package dev.nocturne.library.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.FilterInputStream

class PixelSizeTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun text(value: String) = value.toByteArray(Charsets.US_ASCII)

    // 800 by 310 throughout.
    private val png =
        bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13) + text("IHDR") +
            bytes(0, 0, 0x03, 0x20, 0, 0, 0x01, 0x36, 8, 6, 0, 0, 0)

    /** A frame behind [ahead] bytes of something else, as a photo's details are. */
    private fun jpg(ahead: Int): ByteArray {
        val segment = ahead + 2
        return bytes(0xFF, 0xD8, 0xFF, 0xE1, segment shr 8, segment and 0xFF) + ByteArray(ahead) +
            bytes(0xFF, 0xC2, 0, 17, 8, 0x01, 0x36, 0x03, 0x20, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0)
    }

    private fun webp(
        chunk: String,
        data: ByteArray,
    ) = text("RIFF") + bytes(0, 0, 0, 0) + text("WEBP") + text(chunk) + bytes(0, 0, 0, 0) + data

    private val wanted = PixelSize(800, 310)

    @Test
    fun aPngSaysInItsFirstChunk() {
        assertEquals(wanted, pixelSize(png))
    }

    @Test
    fun aJpgSaysAfterWhatIsAheadOfItsFrame() {
        assertEquals(wanted, pixelSize(jpg(ahead = 40)))
    }

    @Test
    fun allThreeKindsOfWebpAreRead() {
        val lossy = bytes(0, 0, 0, 0x9D, 0x01, 0x2A, 0x20, 0x03, 0x36, 0x01)
        // 799 and 309 packed into fourteen bits each.
        val lossless = bytes(0x2F, 0x1F, 0x43, 0x4D, 0x00, 0, 0, 0, 0, 0)
        val extended = bytes(0, 0, 0, 0, 0x1F, 0x03, 0, 0x35, 0x01, 0)
        assertEquals(wanted, pixelSize(webp("VP8 ", lossy)))
        assertEquals(wanted, pixelSize(webp("VP8L", lossless)))
        assertEquals(wanted, pixelSize(webp("VP8X", extended)))
    }

    @Test
    fun cutShortOrNotAPictureSaysNothing() {
        assertNull(pixelSize(png.copyOf(18)))
        assertNull(pixelSize(jpg(ahead = 40).copyOf(30)))
        assertNull(pixelSize(webp("VP8 ", bytes(0, 0))))
        assertNull(pixelSize(text("<html>not a picture</html>")))
    }

    @Test
    fun aStreamIsReadUntilTheSizeIsKnown() {
        val trickle =
            object : FilterInputStream(ByteArrayInputStream(jpg(ahead = 9000))) {
                override fun read(buffer: ByteArray) = read(buffer, 0, minOf(buffer.size, 7))
            }
        assertEquals(wanted, sizeFrom(trickle))
        assertNull(sizeFrom(ByteArrayInputStream(png.copyOf(12))))
    }
}
