package dev.nocturne.library.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LyricChangeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun shiftingMovesLineAndWordStampsAndNothingElse() {
        val text = "[ti:Song]\r\n[00:01.50][01:00.00]<00:01.50>one <00:01.90>two [2]\r\n[00:59.950]three"
        assertEquals(
            "[ti:Song]\r\n[00:01.60][01:00.10]<00:01.60>one <00:02.00>two [2]\r\n[01:00.050]three",
            shiftLyrics(text, 100),
        )
    }

    @Test
    fun shiftingSoonerStopsAtTheStartAndKeepsHundredths() {
        assertEquals("[00:00.00]a\n[00:00.90]b", shiftLyrics("[00:00.05]a\n[00:01]b", -100))
        assertEquals("plain words", shiftLyrics("plain words", -100))
        assertEquals("[00:01]b", shiftLyrics("[00:01]b", 0))
    }

    @Test
    fun censoredWordsComeBackInTheirOwnCapitals() {
        val result = uncensor("Oh F***, sh*t!\nf**kin' F**KING b*tches, f*** you")
        assertEquals("Oh Fuck, shit!\nfuckin' FUCKING bitches, fuck you", result.text)
        assertEquals(1, result.restored.single { it.written == "F***" }.times)
        assertEquals("fuck", result.restored.single { it.written == "f***" }.word)
        assertTrue(result.unknown.isEmpty())
    }

    @Test
    fun whatCannotBeToldIsLeftAlone() {
        val result = uncensor("*sighs* **** and z***, love* [00:01.00]<00:01.00>d**n")
        assertEquals("*sighs* **** and z***, love* [00:01.00]<00:01.00>damn", result.text)
        assertEquals(listOf("****", "z***"), result.unknown)
    }

    @Test
    fun onlyTheWordsChosenAreLookedFor() {
        assertEquals("sh*t heck", uncensor("sh*t h**k", listOf("heck")).text)
    }

    @Test
    fun aShownFileIsNamedAndCanBeWrittenOver() {
        val track = folder.newFile("song.wav").toPath()
        val file = File(folder.root, "song.lrc").apply { writeText("[00:01.00]one") }
        val held = shownLyrics(track, LyricPreference.MostDetailed)!!
        assertEquals(LyricPlace.InFile(file.toPath()), held.place)
        assertTrue(rewriteLyrics(track, held.place, shiftLyrics(held.text, 100)))
        assertEquals("[00:01.10]one", file.readText())
        assertEquals(listOf("song.lrc", "song.wav"), folder.root.list()!!.sorted())
    }

    @Test
    fun replacingLeavesOnlyTheNewLyrics() {
        val track = folder.newFile("song.wav").toPath()
        val old = File(folder.root, "song.lrc").apply { writeText("[00:01.00]old") }
        val replaced = replaceLyrics(track, "[00:01.00]<00:01.00>new", wordByWord = true, tag = null)!!
        assertTrue(replaced.stayed.isEmpty())
        assertFalse(old.exists())
        assertEquals("[00:01.00]<00:01.00>new", File(folder.root, "song.elrc").readText())
    }

    @Test
    fun removingTakesEveryLyricFile() {
        val track = folder.newFile("song.wav").toPath()
        File(folder.root, "song.lrc").writeText("a")
        File(folder.root, "song.elrc").writeText("b")
        assertEquals(2, lyricPlaces(track).size)
        assertTrue(removeLyrics(track).isEmpty())
        assertTrue(lyricPlaces(track).isEmpty())
    }
}
