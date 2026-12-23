package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Test

/** Several artists or genres on one song, however the format writes them. */
class SeveralValuesTest {
    private fun source(bytes: ByteArray) = ByteArrayTagSource(bytes)

    @Test
    fun repeatedVorbisFieldsAreAllKept() {
        val comments =
            listOf("ARTIST" to "Aaron Smith", "artist" to "Luvli", "TITLE" to "first", "TITLE" to "second")
        val tags = VorbisComments.parse(Fixtures.vorbisComments(comments))
        assertEquals("Aaron Smith;Luvli", tags.artist)
        assertEquals("second", tags.title)
    }

    @Test
    fun semicolonsSplitButNamesWithOtherMarksStayWhole() {
        val comments =
            listOf(
                "ARTIST" to "Earth, Wind & Fire;; K/DA",
                "ALBUMARTIST" to "Meg &amp; Dia",
                "GENRE" to "Pop/Rock",
                "GENRE" to "pop/rock",
            )
        val tags = VorbisComments.parse(Fixtures.vorbisComments(comments))
        assertEquals("Earth, Wind & Fire;K/DA", tags.artist)
        assertEquals("Meg & Dia", tags.albumArtist)
        assertEquals("Pop/Rock", tags.genre)
    }

    @Test
    fun id3NulSeparatedValuesAreAllKept() {
        val tag =
            Fixtures.Id3.tag(
                listOf(Fixtures.Id3.textFrame("TPE1", "One\u0000Two\u0000", version = 4, encoding = 3)),
                version = 4,
            )
        assertEquals("One;Two", Id3v2Parser.parse(source(tag)).artist)
    }

    @Test
    fun mp4ItemsWithSeveralDataBoxesAreAllKept() {
        val item =
            Fixtures.Mp4.box(
                "\u00A9ART",
                Fixtures.Mp4.dataBox(1, "One".toByteArray()) + Fixtures.Mp4.dataBox(1, "Two".toByteArray()),
            )
        assertEquals("One;Two", Mp4Parser.parse(source(Fixtures.Mp4.file(listOf(item)))).artist)
    }

    @Test
    fun apeNulSeparatedValuesAreAllKept() {
        val tags = ApeParser.parse(source(Fixtures.ape(listOf("Artist" to "One\u0000Two"))))
        assertEquals("One;Two", tags?.artist)
    }
}
