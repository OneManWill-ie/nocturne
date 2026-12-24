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

class TranslatedTitleWriterTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val audio = byteArrayOf(-1, -5) + ByteArray(2000) { it.toByte() }

    private fun file(
        name: String,
        bytes: ByteArray,
    ): Path = temp.newFile(name).toPath().also { Files.write(it, bytes) }

    private fun tags(path: Path) = FileTagSource(path).use(AllTags::extract)

    private fun frame(
        id: String,
        data: ByteArray,
    ) = id.toByteArray() + ByteArray(4) { (data.size shr (8 * (3 - it))).toByte() } + byteArrayOf(0, 0) + data

    private fun mp3(
        major: Byte,
        vararg frames: ByteArray,
    ): ByteArray {
        val body = frames.fold(ByteArray(0)) { all, one -> all + one } + ByteArray(200)
        val size = ByteArray(4) { ((body.size shr (7 * (3 - it))) and 0x7F).toByte() }
        return "ID3".toByteArray() + byteArrayOf(major, 0, 0) + size + body + audio
    }

    private val title = frame("TIT2", byteArrayOf(0) + "Yoru".toByteArray())

    private fun little(value: Int) = ByteArray(4) { (value shr (8 * it)).toByte() }

    private fun flac(vararg entries: String): ByteArray {
        var comments = little(4) + "test".toByteArray() + little(entries.size)
        entries.forEach { comments += little(it.toByteArray().size) + it.toByteArray() }

        fun block(
            type: Int,
            data: ByteArray,
        ) = byteArrayOf(type.toByte(), 0, (data.size shr 8).toByte(), data.size.toByte()) + data

        return "fLaC".toByteArray() + block(0, ByteArray(34)) + block(4, comments) + block(0x81, ByteArray(200)) + audio
    }

    private fun addsTo(path: Path) {
        val before = tags(path)
        assertTrue(TranslatedTitleWriter.write(path, "Night – 夜"))
        assertEquals(before + ("TRANSLATEDTITLE" to listOf("Night – 夜")), tags(path))
        assertArrayEquals(audio, Files.readAllBytes(path).takeLast(audio.size).toByteArray())
    }

    @Test
    fun addsATagToAFlac() {
        addsTo(file("a.flac", flac("TITLE=Yoru", "ARTIST=A")))
    }

    @Test
    fun addsATextFrameToEitherKindOfMp3Tag() {
        addsTo(file("a.mp3", mp3(3, title)))
        addsTo(file("b.mp3", mp3(4, title)))
    }

    @Test
    fun aTranslationAlreadyThereIsLeftAlone() {
        val bytes = flac("TITLE=Yoru", "Translated Title=Evening")
        val path = file("c.flac", bytes)

        assertFalse(TranslatedTitleWriter.write(path, "Night"))
        assertArrayEquals(bytes, Files.readAllBytes(path))
    }

    @Test
    fun whatCannotBeWrittenIsUntouched() {
        val path = file("d.m4a", ByteArray(64))

        assertFalse(TranslatedTitleWriter.write(path, "Night"))
        assertArrayEquals(ByteArray(64), Files.readAllBytes(path))
        assertEquals(1, temp.root.list()!!.size)
    }
}
