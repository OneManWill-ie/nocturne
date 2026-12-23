package dev.nocturne.library.tags

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.Base64

class ArtExtractorTest {
    private val front = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3)
    private val back = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 9)

    private fun iso(text: String) = text.toByteArray(Charsets.ISO_8859_1)

    private fun picture(
        type: Int,
        data: ByteArray,
    ): ByteArray =
        Fixtures.u32Be(type) + Fixtures.u32Be(10) + iso("image/jpeg") + Fixtures.u32Be(0) +
            ByteArray(16) + Fixtures.u32Be(data.size) + data

    private fun extract(bytes: ByteArray) = ArtExtractor.extract(ByteArrayTagSource(bytes))

    @Test
    fun flacPrefersTheFrontCover() {
        val rear = picture(4, back)
        val cover = picture(3, front)
        val file =
            iso("fLaC") + byteArrayOf(6) + Fixtures.u24Be(rear.size) + rear +
                byteArrayOf((0x80 or 6).toByte()) + Fixtures.u24Be(cover.size) + cover
        assertArrayEquals(front, extract(file))
    }

    @Test
    fun opusReadsTheBase64PictureComment() {
        val encoded = Base64.getEncoder().encodeToString(picture(3, front))
        assertArrayEquals(front, extract(Fixtures.oggOpus(listOf("METADATA_BLOCK_PICTURE" to encoded))))
    }

    @Test
    fun id3ReadsApic() {
        val body = byteArrayOf(0) + iso("image/jpeg") + byteArrayOf(0, 3) + iso("art") + byteArrayOf(0) + front
        val frame = iso("APIC") + Fixtures.u32Be(body.size) + byteArrayOf(0, 0) + body
        assertArrayEquals(front, extract(Fixtures.Id3.tag(listOf(frame))))
    }

    @Test
    fun mp4ReadsCovr() {
        val file = Fixtures.Mp4.file(listOf(Fixtures.Mp4.box("covr", Fixtures.Mp4.dataBox(13, front))))
        assertArrayEquals(front, extract(file))
    }

    @Test
    fun filesWithoutArtGiveNull() {
        assertNull(extract(Fixtures.flac(listOf("TITLE" to "x"))))
        assertNull(extract(Fixtures.oggOpus(listOf("TITLE" to "x"))))
    }

    /** Real-library check, skipped where the user's Opus library is absent. */
    @Test
    fun realOpusFilesYieldImages() {
        val root = Path.of("G:", "Music", "_lossy_opus")
        assumeTrue("user opus library not present", Files.isDirectory(root))
        val sample =
            Files.walk(root).use { stream ->
                stream.filter { it.toString().endsWith(".opus") }.limit(50).toArray().map { it as Path }
            }
        val withArt =
            sample.count { path ->
                val art = FileTagSource(path).use(ArtExtractor::extract)
                art != null && isImage(art)
            }
        assertTrue("art in $withArt/${sample.size}", withArt * 2 > sample.size)
    }

    private fun isImage(data: ByteArray): Boolean =
        data.size > 4 && (data[0] == 0xFF.toByte() && data[1] == 0xD8.toByte() || data[1] == 'P'.code.toByte())
}
