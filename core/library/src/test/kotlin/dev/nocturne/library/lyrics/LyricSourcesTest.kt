package dev.nocturne.library.lyrics

import dev.nocturne.library.tags.ByteArrayTagSource
import dev.nocturne.library.tags.Fixtures
import dev.nocturne.library.tags.LyricsExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LyricSourcesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun extract(bytes: ByteArray) = LyricsExtractor.extract(ByteArrayTagSource(bytes))

    @Test
    fun everyFormatGivesUpItsLyrics() {
        val comments = listOf("UNSYNCEDLYRICS" to "a", "Lyrics" to "b", "TITLE" to "no")
        assertEquals(listOf("a", "b"), extract(Fixtures.flac(comments)))
        assertEquals(listOf("a", "b"), extract(Fixtures.oggOpus(comments)))
        assertEquals(listOf("c"), extract(Fixtures.ape(listOf("Lyrics" to "c", "Title" to "no"))))
        val atom = Fixtures.Mp4.file(listOf(Fixtures.Mp4.textItem("\u00A9lyr", "d")))
        assertEquals(listOf("d"), extract(atom))
        val frames =
            listOf(
                Fixtures.Id3.textFrame("USLT", "eng\u0000e"),
                Fixtures.Id3.txxxFrame("LYRICS", "f"),
            )
        assertEquals(listOf("e", "f"), extract(Fixtures.Id3.tag(frames)))
    }

    @Test
    fun aFileBesideTheSongIsFoundByName() {
        val song = folder.newFile("song.flac")
        song.writeBytes(Fixtures.flac(listOf("LYRICS" to "plain words")))
        val beside = folder.newFile("song.lrc")
        beside.writeText("[00:01.00]timed")

        assertEquals("timed", readLyrics(song.toPath(), LyricPreference.MostDetailed)!!.lines.single().text)
        assertEquals("plain words", readLyrics(song.toPath(), LyricPreference.EmbeddedFirst)!!.lines.single().text)

        folder.newFile("song.elrc").writeText("[00:01.00]<00:01.00>worded")
        assertEquals(LyricSync.Words, readLyrics(song.toPath(), LyricPreference.MostDetailed)!!.sync)
    }

    @Test
    fun aSongWithNeitherHasNone() {
        val song = folder.newFile("bare.flac")
        song.writeBytes(Fixtures.flac(listOf("TITLE" to "x")))

        assertNull(readLyrics(song.toPath(), LyricPreference.MostDetailed))
    }
}
