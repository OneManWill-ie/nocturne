package dev.nocturne.library.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Path

class FoundLyricsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun song(): Path = File(folder.newFolder("music"), "song.mp3").apply { writeText("not audio") }.toPath()

    private fun kept() = KeptLyrics(File(folder.root, "kept"))

    private fun shown(
        track: Path,
        kept: KeptLyrics,
    ) = readLyrics(track, LyricPreference.MostDetailed, kept)?.lines?.map { it.text }

    @Test
    fun whatIsFoundIsKeptInsideTheApp() {
        val track = song()
        keepFoundLyrics(track, "[00:01.00]<00:01.00>la", wordByWord = true, kept())
        assertEquals(emptyList<Path>(), lyricFiles(track))
        assertEquals(listOf("la"), shown(track, kept()))
        assertEquals(kept().file(track, wordByWord = true), unsavedLyrics(track, kept()))
    }

    @Test
    fun savingAsAFilePutsItBesideTheSong() {
        val track = song()
        val saved = writeLyricFile(track, "[00:01.00] la", wordByWord = false)
        assertEquals(track.resolveSibling("song.lrc"), saved)
        assertEquals(listOf("la"), shown(track, kept()))
    }

    @Test
    fun nothingIsEverReplaced() {
        val track = song()
        val own = track.resolveSibling("song.lrc").toFile().apply { writeText("mine") }
        assertNull(keepFoundLyrics(track, "theirs", wordByWord = false, kept()))
        assertNull(writeLyricFile(track, "theirs", wordByWord = false))
        assertEquals("mine", own.readText())
    }

    @Test
    fun aFileOfTheUsersOwnOutranksOneKept() {
        val track = song()
        keepFoundLyrics(track, "[00:01.00]<00:01.00>found", wordByWord = true, kept())
        track.resolveSibling("song.lrc").toFile().writeText("mine")
        assertEquals(listOf("mine"), shown(track, kept()))
        assertNull(unsavedLyrics(track, kept()))
    }

    @Test
    fun whatIsKeptIsToldApartFromWhatIsAmongTheMusic() {
        val track = song()

        assertTrue(kept().holds(kept().file(track, wordByWord = false)))
        assertFalse(kept().holds(track.resolveSibling("song.lrc")))
    }
}
