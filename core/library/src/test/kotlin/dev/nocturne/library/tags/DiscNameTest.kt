package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiscNameTest {
    private fun flac(vararg entries: Pair<String, String>) = FlacParser.parse(ByteArrayTagSource(Fixtures.flac(entries.toList())))

    @Test
    fun readsDiscName() {
        assertEquals("Juggernaut: Alpha", flac("DISCNAME" to "Juggernaut: Alpha").discName)
    }

    @Test
    fun readsDiscSubtitleAsOtherTaggersWriteIt() {
        assertEquals("Omega", flac("DISCSUBTITLE" to "Omega").discName)
        assertEquals("Alpha", flac("DISCSUBTITLE" to "Omega", "DISCNAME" to "Alpha").discName)
    }

    @Test
    fun readsTheDiscTitleOfAnMp3() {
        val framed = Fixtures.Id3.tag(listOf(Fixtures.Id3.textFrame("TSST", "Alpha")))
        assertEquals("Alpha", Id3v2Parser.parse(ByteArrayTagSource(framed)).discName)

        val named = Fixtures.Id3.tag(listOf(Fixtures.Id3.txxxFrame("DISCNAME", "Omega")))
        assertEquals("Omega", Id3v2Parser.parse(ByteArrayTagSource(named)).discName)
    }

    @Test
    fun isNullWithoutOne() {
        assertNull(flac("DISCNUMBER" to "1").discName)
    }
}
