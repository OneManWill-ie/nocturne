package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The BANDMEMBERS field keeps its lines, and the first one given counts. */
class BandMembersTagTest {
    private val list = "Jane Doe|vocals|2014–present\nJohn Smith|drums|2014"

    private fun source(bytes: ByteArray) = ByteArrayTagSource(bytes)

    @Test
    fun vorbisKeepsTheNewlinesAndTakesTheFirstField() {
        val tags =
            VorbisComments.parse(Fixtures.vorbisComments(listOf("BandMembers" to list, "BANDMEMBERS" to "Other|2000")))
        assertEquals(list, tags.bandMembers)
    }

    @Test
    fun id3UserTextIsRead() {
        val tag = Fixtures.Id3.tag(listOf(Fixtures.Id3.txxxFrame("BANDMEMBERS", list, version = 4, encoding = 3)), version = 4)
        assertEquals(list, Id3v2Parser.parse(source(tag)).bandMembers)
    }

    @Test
    fun mp4FreeformAndApeAreRead() {
        val mp4 = Fixtures.Mp4.file(listOf(Fixtures.Mp4.freeform("BANDMEMBERS", list)))
        assertEquals(list, Mp4Parser.parse(source(mp4)).bandMembers)
        assertEquals(list, ApeParser.parse(source(Fixtures.ape(listOf("BandMembers" to list)))).bandMembers)
    }

    @Test
    fun withoutTheFieldThereIsNone() {
        assertNull(VorbisComments.parse(Fixtures.vorbisComments(listOf("TITLE" to "x"))).bandMembers)
    }
}
