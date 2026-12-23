package dev.nocturne.library.tags

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

class RatingWriterTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun file(
        name: String,
        bytes: ByteArray,
    ): Path = temp.newFile(name).toPath().also { Files.write(it, bytes) }

    private fun tags(path: Path) = FileTagSource(path).use(TagParser::parse)

    private fun little(value: Int) = ByteArray(4) { (value shr (8 * it)).toByte() }

    private fun comments(vararg entries: String): ByteArray {
        var out = little(4) + "test".toByteArray() + little(entries.size)
        entries.forEach { out += little(it.toByteArray().size) + it.toByteArray() }
        return out
    }

    /** A page per packet group; packets longer than 255 segments spill over. */
    private fun pages(
        packets: List<ByteArray>,
        firstSequence: Int,
        granule: Long,
    ): List<ByteArray> {
        val segments =
            packets.flatMap { packet ->
                (0..packet.size / 255).map { packet.copyOfRange(it * 255, minOf(packet.size, it * 255 + 255)) }
            }
        return segments.chunked(255).mapIndexed { index, group ->
            val payload = group.fold(ByteArray(0)) { all, part -> all + part }
            val lacing = ByteArray(group.size) { group[it].size.toByte() }
            OggPage(0, granule, 77, firstSequence + index, lacing, payload).bytes()
        }
    }

    /** OpusHead, a comment packet big enough to need two pages, then three audio pages. */
    private fun opus(vararg entries: String): ByteArray {
        val art = "METADATA_BLOCK_PICTURE=" + "A".repeat(70_000)
        val head = pages(listOf("OpusHead".toByteArray() + ByteArray(11)), 0, 0)
        val tags = pages(listOf("OpusTags".toByteArray() + comments(*entries, art)), 1, 0)
        val audio =
            (0 until 3).flatMap { pages(listOf(ByteArray(600) { i -> (i + it).toByte() }), 1 + tags.size + it, 960L) }
        return (head + tags + audio).fold(ByteArray(0)) { all, page -> all + page }
    }

    private fun sequences(bytes: ByteArray): List<Int> {
        val source = ByteArrayTagSource(bytes)
        val found = ArrayList<Int>()
        var at = 0L
        while (at < source.length) {
            val page = OggPage.read(source, at)!!
            assertArrayEquals(page.bytes(), source.read(at, page.size))
            found.add(page.sequence)
            at += page.size
        }
        return found
    }

    @Test
    fun opusRatingIsAddedAndPagesStayNumbered() {
        val path = file("a.opus", opus("TITLE=Song"))
        assertTrue(RatingWriter.write(path, 4))
        assertEquals(4, tags(path).ratingStars)
        assertEquals("Song", tags(path).title)
        val numbers = sequences(Files.readAllBytes(path))
        assertEquals(numbers.indices.toList(), numbers)
    }

    @Test
    fun anExistingKeyKeepsItsSpellingAndZeroRemovesIt() {
        val path = file("b.opus", opus("Rating=2", "TITLE=Song"))
        assertTrue(RatingWriter.write(path, 5))
        assertTrue(String(Files.readAllBytes(path), Charsets.ISO_8859_1).contains("Rating=5"))
        assertTrue(RatingWriter.write(path, 0))
        assertFalse(String(Files.readAllBytes(path), Charsets.ISO_8859_1).contains("Rating="))
    }

    @Test
    fun anUnchangedRatingLeavesTheFileAlone() {
        val bytes = opus("RATING=3")
        val path = file("c.opus", bytes)
        assertTrue(RatingWriter.write(path, 3))
        assertArrayEquals(bytes, Files.readAllBytes(path))
    }

    private fun id3(
        vararg frames: ByteArray,
        padding: Int,
    ): ByteArray {
        val body = frames.fold(ByteArray(0)) { all, frame -> all + frame } + ByteArray(padding)
        val size = ByteArray(4) { ((body.size shr (7 * (3 - it))) and 0x7F).toByte() }
        return "ID3".toByteArray() + byteArrayOf(3, 0, 0) + size + body
    }

    private fun frame(
        id: String,
        data: ByteArray,
    ) = id.toByteArray() + ByteArray(4) { (data.size shr (8 * (3 - it))).toByte() } + byteArrayOf(0, 0) + data

    private val audio = byteArrayOf(-1, -5) + ByteArray(2000) { it.toByte() }
    private val title = frame("TIT2", byteArrayOf(0) + "Song".toByteArray())

    @Test
    fun mp3GainsAPopmFrameWithoutMovingTheAudio() {
        val path = file("a.mp3", id3(title, padding = 100) + audio)
        val size = Files.size(path)
        assertTrue(RatingWriter.write(path, 4))
        assertEquals(4, tags(path).ratingStars)
        assertEquals("Song", tags(path).title)
        assertEquals(size, Files.size(path))
        assertArrayEquals(audio, Files.readAllBytes(path).takeLast(audio.size).toByteArray())
    }

    @Test
    fun mp3ExistingPopmKeepsItsOwnerAndPlayCount() {
        val popm = frame("POPM", "me@pc".toByteArray() + byteArrayOf(0, 64, 0, 0, 0, 9))
        val path = file("b.mp3", id3(title, popm, padding = 0) + audio)
        assertTrue(RatingWriter.write(path, 5))
        val text = String(Files.readAllBytes(path), Charsets.ISO_8859_1)
        assertTrue(text.contains("me@pc\u0000\u00ff\u0000\u0000\u0000\u0009"))
    }

    @Test
    fun mp3WithoutATagGetsOne() {
        val path = file("c.mp3", audio)
        assertTrue(RatingWriter.write(path, 2))
        assertEquals(2, tags(path).ratingStars)
        assertArrayEquals(audio, Files.readAllBytes(path).takeLast(audio.size).toByteArray())
    }

    @Test
    fun flacRatingGoesIntoThePadding() {
        fun block(
            type: Int,
            data: ByteArray,
        ) = byteArrayOf(type.toByte(), 0, (data.size shr 8).toByte(), data.size.toByte()) + data

        val flac =
            "fLaC".toByteArray() + block(0, ByteArray(34)) + block(4, comments("TITLE=Song")) +
                block(0x81, ByteArray(200)) + audio
        val path = file("a.flac", flac)
        assertTrue(RatingWriter.write(path, 1))
        assertEquals(1, tags(path).ratingStars)
        assertEquals(flac.size.toLong(), Files.size(path))
    }

    @Test
    fun whatCannotBeWrittenSafelyIsLeftUntouched() {
        val broken = "OggS".toByteArray() + ByteArray(50)
        val unsynchronised = id3(title, padding = 0).also { it[5] = 0x80.toByte() } + audio
        listOf("x.opus" to broken, "y.mp3" to unsynchronised, "z.m4a" to ByteArray(64)).forEach { (name, bytes) ->
            val path = file(name, bytes)
            assertFalse(RatingWriter.write(path, 3))
            assertArrayEquals(bytes, Files.readAllBytes(path))
        }
        assertEquals(3, temp.root.list()!!.size)
    }

    /**
     * Rates real files in the folder named by NOCTURNE_RATE_DIR (copies made
     * for the purpose), so an outside decoder can check them.
     */
    @Test
    fun ratesSampleFilesWhenAskedTo() {
        val folder = System.getenv("NOCTURNE_RATE_DIR") ?: return
        val failed =
            Files.list(Path.of(folder)).use { files ->
                files.filter { !RatingWriter.write(it, if (tags(it).ratingStars == 4) 2 else 4) }
                    .map { it.fileName.toString() }
                    .toList()
            }
        println("rating writer refused: $failed")
        assertTrue(failed.isEmpty())
    }
}
