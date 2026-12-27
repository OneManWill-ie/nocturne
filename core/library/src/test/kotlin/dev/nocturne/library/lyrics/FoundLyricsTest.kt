package dev.nocturne.library.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun savedBesideTheSongWhenAskedTo() {
        val track = song()
        val saved = saveFoundLyrics(track, "[00:01.00] la", wordByWord = false, beside = true, kept())
        assertEquals(track.resolveSibling("song.lrc"), saved)
        assertEquals(listOf("la"), shown(track, kept()))
    }

    @Test
    fun savedInsideTheAppOtherwise() {
        val track = song()
        saveFoundLyrics(track, "[00:01.00]<00:01.00>la", wordByWord = true, beside = false, kept())
        assertEquals(emptyList<Path>(), lyricFiles(track))
        assertEquals(listOf("la"), shown(track, kept()))
    }

    @Test
    fun nothingIsEverReplaced() {
        val track = song()
        val own = track.resolveSibling("song.lrc").toFile().apply { writeText("mine") }
        assertNull(saveFoundLyrics(track, "theirs", wordByWord = false, beside = true, kept()))
        assertEquals("mine", own.readText())
    }

    @Test
    fun aFileOfTheUsersOwnOutranksOneKept() {
        val track = song()
        saveFoundLyrics(track, "[00:01.00]<00:01.00>found", wordByWord = true, beside = false, kept())
        track.resolveSibling("song.lrc").toFile().writeText("mine")
        assertEquals(listOf("mine"), shown(track, kept()))
    }
}
