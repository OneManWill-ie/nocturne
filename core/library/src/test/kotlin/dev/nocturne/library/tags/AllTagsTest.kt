package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Test

class AllTagsTest {
    private fun tags(bytes: ByteArray) = AllTags.extract(ByteArrayTagSource(bytes))

    @Test
    fun oneNameForATagHoweverItIsSpelt() {
        assertEquals("MUSICBRAINZ_TRACKID", tagName("MusicBrainz Track Id"))
        assertEquals("MUSICBRAINZ_TRACKID", tagName("musicbrainz_trackid"))
        assertEquals("ALBUMARTIST", tagName("Album Artist"))
        assertEquals("MY_TAG", tagName("my tag"))
    }

    @Test
    fun anyVorbisCommentIsThereByName() {
        val found = tags(Fixtures.flac(listOf("artist" to "One", "ARTIST" to "Two", "My Tag" to "x")))

        assertEquals(listOf("One", "Two"), found["ARTIST"])
        assertEquals(listOf("x"), found["MY_TAG"])
    }

    @Test
    fun id3FramesGoByTheSameNames() {
        val found =
            tags(
                Fixtures.Id3.tag(
                    listOf(
                        Fixtures.Id3.textFrame("TPE1", "One"),
                        Fixtures.Id3.textFrame("TCOM", "Writer"),
                        Fixtures.Id3.txxxFrame("MusicBrainz Album Id", "abc"),
                    ),
                ),
            )

        assertEquals(listOf("One"), found["ARTIST"])
        assertEquals(listOf("Writer"), found["COMPOSER"])
        assertEquals(listOf("abc"), found["MUSICBRAINZ_ALBUMID"])
    }

    @Test
    fun mp4AtomsAndFreeformItemsGoByTheSameNames() {
        val found =
            tags(
                Fixtures.Mp4.file(
                    listOf(
                        Fixtures.Mp4.textItem("\u00A9ART", "One"),
                        Fixtures.Mp4.freeform("MusicBrainz Track Id", "abc"),
                    ),
                ),
            )

        assertEquals(listOf("One"), found["ARTIST"])
        assertEquals(listOf("abc"), found["MUSICBRAINZ_TRACKID"])
    }

    @Test
    fun apeItemsGoByTheSameNames() {
        val found = tags(Fixtures.ape(listOf("Album Artist" to "Various", "Year" to "1999")))

        assertEquals(listOf("Various"), found["ALBUMARTIST"])
        assertEquals(listOf("1999"), found["DATE"])
    }
}
