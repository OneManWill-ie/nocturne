package dev.nocturne.library.tags

import dev.nocturne.library.lyrics.LyricPlace
import dev.nocturne.library.lyrics.replaceLyrics
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

private const val WORDS = "[00:01.00]<00:01.00>la <00:01.50>di\n[00:02.00]<00:02.00>da – 夜"

class LyricsTagWriterTest {
    @get:Rule
    val temp = TemporaryFolder()

    @After
    fun forgetNames() {
        LyricsExtractor.alsoNames = emptySet()
    }

    private val audio = byteArrayOf(-1, -5) + ByteArray(2000) { it.toByte() }

    private fun file(
        name: String,
        bytes: ByteArray,
    ): Path = temp.newFile(name).toPath().also { Files.write(it, bytes) }

    private fun lyrics(path: Path) = FileTagSource(path).use { LyricsExtractor.extract(it) }

    private fun parsed(path: Path) = FileTagSource(path).use(TagParser::parse)

    private fun frame(
        id: String,
        data: ByteArray,
    ) = id.toByteArray() + ByteArray(4) { (data.size shr (8 * (3 - it))).toByte() } + byteArrayOf(0, 0) + data

    private fun mp3(
        major: Byte,
        padding: Int = 20,
    ): ByteArray {
        val body = frame("TIT2", byteArrayOf(0) + "Yoru".toByteArray()) + ByteArray(padding)
        val size = ByteArray(4) { ((body.size shr (7 * (3 - it))) and 0x7F).toByte() }
        return "ID3".toByteArray() + byteArrayOf(major, 0, 0) + size + body + audio
    }

    private fun little(value: Int) = ByteArray(4) { (value shr (8 * it)).toByte() }

    private fun flac(vararg entries: String): ByteArray {
        var comments = little(4) + "test".toByteArray() + little(entries.size)
        entries.forEach { comments += little(it.toByteArray().size) + it.toByteArray() }

        fun block(
            type: Int,
            data: ByteArray,
        ) = byteArrayOf(type.toByte(), 0, (data.size shr 8).toByte(), data.size.toByte()) + data

        return "fLaC".toByteArray() + block(0, ByteArray(34)) + block(4, comments) + block(0x81, ByteArray(8)) + audio
    }

    private fun opus(): ByteArray {
        fun page(
            packet: ByteArray,
            sequence: Int,
        ) = OggPage(0, if (sequence < 2) 0 else 960, 7, sequence, byteArrayOf(packet.size.toByte()), packet).bytes()

        val comments = little(4) + "test".toByteArray() + little(1) + little(10) + "TITLE=Yoru".toByteArray()
        return page("OpusHead".toByteArray() + ByteArray(11), 0) + page("OpusTags".toByteArray() + comments, 1) +
            page(ByteArray(100) { it.toByte() }, 2)
    }

    private fun writesAndRemoves(
        path: Path,
        name: String,
    ) {
        val before = parsed(path)
        assertTrue(LyricsTagWriter.write(path, name, WORDS))
        assertEquals(listOf(WORDS), lyrics(path))
        assertEquals(before, parsed(path))
        assertTrue(LyricsTagWriter.remove(path, name, WORDS))
        assertEquals(emptyList<String>(), lyrics(path))
        assertEquals(before, parsed(path))
    }

    @Test
    fun goesIntoAFlacCommentAndBackOut() {
        val path = file("a.flac", flac("TITLE=Yoru"))
        writesAndRemoves(path, "LYRICS")
        assertArrayEquals(audio, Files.readAllBytes(path).takeLast(audio.size).toByteArray())
    }

    @Test
    fun goesIntoEitherKindOfMp3Tag() {
        for ((name, major) in listOf("a.mp3" to 3, "b.mp3" to 4)) {
            val path = file(name, mp3(major.toByte()))
            writesAndRemoves(path, "UNSYNCEDLYRICS")
            assertArrayEquals(audio, Files.readAllBytes(path).takeLast(audio.size).toByteArray())
        }
    }

    @Test
    fun goesIntoAnOpusFile() {
        writesAndRemoves(file("a.opus", opus()), "LYRICS")
    }

    @Test
    fun theUsualNameIsTheFramePlayersLookFor() {
        val path = file("c.mp3", mp3(3))
        assertTrue(LyricsTagWriter.write(path, "LYRICS", "words"))
        assertTrue(String(Files.readAllBytes(path), Charsets.ISO_8859_1).contains("USLT"))
    }

    @Test
    fun aNameOfTheUsersOwnIsReadBackOnceKnown() {
        val path = file("d.mp3", mp3(4))
        assertTrue(LyricsTagWriter.write(path, "MY LYRICS", "words"))
        assertEquals(emptyList<String>(), lyrics(path))
        LyricsExtractor.alsoNames = setOf("MY LYRICS")
        assertEquals(listOf("words"), lyrics(path))
    }

    @Test
    fun lyricsAlreadyThereAreNeverReplaced() {
        val bytes = flac("TITLE=Yoru", "UNSYNCEDLYRICS=mine")
        val path = file("e.flac", bytes)
        assertFalse(LyricsTagWriter.write(path, "LYRICS", "theirs"))
        assertArrayEquals(bytes, Files.readAllBytes(path))
    }

    @Test
    fun aTagInUseForSomethingElseIsNotWrittenOver() {
        val bytes = flac("TITLE=Yoru")
        val path = file("f.flac", bytes)
        assertFalse(LyricsTagWriter.write(path, "TITLE", "words"))
        assertArrayEquals(bytes, Files.readAllBytes(path))
    }

    @Test
    fun onlyTheWordsThatWereWrittenAreRemoved() {
        val path = file("g.flac", flac("LYRICS=changed since"))
        assertFalse(LyricsTagWriter.remove(path, "LYRICS", WORDS))
        assertEquals(listOf("changed since"), lyrics(path))
    }

    @Test
    fun lyricsCanBeReplacedWhenAskedTo() {
        val path = file("i.flac", flac("TITLE=Yoru", "LYRICS=old"))
        val before = parsed(path)
        assertTrue(LyricsTagWriter.replace(path, "LYRICS", "new"))
        assertEquals(listOf("new"), lyrics(path))
        assertEquals(before, parsed(path))
        assertFalse(LyricsTagWriter.replace(path, "TITLE", "words"))
    }

    @Test
    fun replacingEverythingLeavesOneSetInAnMp3() {
        val path = file("j.mp3", mp3(4))
        assertTrue(LyricsTagWriter.write(path, "UNSYNCEDLYRICS", "old"))
        // The same frame under its other name, which must not be cleared away again.
        val replaced = replaceLyrics(path, "new", wordByWord = false, tag = "LYRICS")!!
        assertEquals(LyricPlace.InTag("LYRICS"), replaced.place)
        assertTrue(replaced.stayed.isEmpty())
        assertEquals(listOf("new"), lyrics(path))
    }

    @Test
    fun replacingInTagsTakesTheOtherTagAndTheFile() {
        val path = file("k.flac", flac("TITLE=Yoru", "UNSYNCEDLYRICS=old"))
        val beside = file("k.lrc", "[00:01.00]old".toByteArray())
        val replaced = replaceLyrics(path, "[00:01.00]new", wordByWord = false, tag = "LYRICS")!!
        assertTrue(replaced.stayed.isEmpty())
        assertEquals(listOf("[00:01.00]new"), lyrics(path))
        assertFalse(Files.exists(beside))
    }

    @Test
    fun aFormatThatCannotBeWrittenIsLeftAlone() {
        val bytes = ByteArray(64)
        val path = file("h.m4a", bytes)
        assertFalse(LyricsTagWriter.write(path, "LYRICS", "words"))
        assertArrayEquals(bytes, Files.readAllBytes(path))
    }

    /**
     * Writes into real files in the folder named by NOCTURNE_LYRIC_DIR (copies
     * made for the purpose), so an outside decoder can check them.
     */
    @Test
    fun writesSampleFilesWhenAskedTo() {
        val folder = System.getenv("NOCTURNE_LYRIC_DIR") ?: return
        val failed =
            Files.list(Path.of(folder)).use { files ->
                files.filter { !LyricsTagWriter.write(it, "LYRICS", WORDS) }.map { it.fileName.toString() }.toList()
            }
        println("lyrics writer refused: $failed")
        assertTrue(failed.isEmpty())
    }
}
