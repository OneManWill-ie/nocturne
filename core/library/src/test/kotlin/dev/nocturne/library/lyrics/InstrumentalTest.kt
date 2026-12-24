package dev.nocturne.library.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstrumentalTest {
    private fun instrumental(source: String) = parseLyrics(source)?.instrumental == true

    @Test
    fun theWordAloneMarksASongHoweverItIsDressed() {
        for (source in listOf("Instrumental", "[Instrumental]", "(INSTRUMENTAL)\n", "* instrumental *")) {
            assertTrue(source, instrumental(source))
        }
        assertTrue(instrumental("[00:00.00]Instrumental\n[03:10.00]"))
        assertTrue(instrumental("[ti:A title]\n[00:01.00] ♪ Instrumental ♪"))
    }

    @Test
    fun soDoesTheMarkLyricSitesUse() {
        assertTrue(instrumental("[au: instrumental]"))
        assertTrue(instrumental("[au:Instrumental]\n\n"))
    }

    @Test
    fun theWordAmongOtherWordsDoesNot() {
        assertFalse(instrumental("Instrumental\nand then somebody sings"))
        assertFalse(instrumental("You were instrumental in this"))
        assertFalse(instrumental("[au: instrumental]\n[00:01.00]Actual words"))
        assertFalse(instrumental("[au: someone]"))
        assertFalse(instrumental(""))
    }

    @Test
    fun wordsBeatAMarkWhicheverSourceIsPreferred() {
        val mark = parseLyrics("Instrumental")
        val words = parseLyrics("Some words")
        for (preference in LyricPreference.entries) {
            assertEquals(words, chooseLyrics(mark, words, preference))
            assertEquals(words, chooseLyrics(words, mark, preference))
            assertEquals(mark, chooseLyrics(mark, null, preference))
        }
    }
}
