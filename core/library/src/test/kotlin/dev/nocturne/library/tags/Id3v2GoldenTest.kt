package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Id3v2GoldenTest {
    private fun parse(bytes: ByteArray): ParsedTags = Id3v2Parser.parse(ByteArrayTagSource(bytes))

    @Test
    fun v23ParsesTextFramesReplayGainAndPopm() {
        val tag =
            Fixtures.Id3.tag(
                listOf(
                    Fixtures.Id3.textFrame("TIT2", "Song"),
                    Fixtures.Id3.textFrame("TPE1", "Artist"),
                    Fixtures.Id3.textFrame("TALB", "Album"),
                    Fixtures.Id3.textFrame("TPE2", "Album Artist"),
                    Fixtures.Id3.textFrame("TRCK", "3/12"),
                    Fixtures.Id3.textFrame("TPOS", "1"),
                    Fixtures.Id3.textFrame("TYER", "2021"),
                    Fixtures.Id3.textFrame("TCON", "Rock"),
                    Fixtures.Id3.txxxFrame("REPLAYGAIN_TRACK_GAIN", "-6.51 dB"),
                    Fixtures.Id3.txxxFrame("REPLAYGAIN_TRACK_PEAK", "0.978151"),
                    Fixtures.Id3.txxxFrame("REPLAYGAIN_ALBUM_GAIN", "-3.20 dB"),
                    Fixtures.Id3.txxxFrame("REPLAYGAIN_ALBUM_PEAK", "0.999023"),
                    Fixtures.Id3.txxxFrame("REPLAYGAIN_REFERENCE_LOUDNESS", "89.0 dB"),
                    Fixtures.Id3.popmFrame("Windows Media Player 9 Series", 128),
                ),
                version = 3,
            )

        val tags = parse(tag)

        assertEquals("Song", tags.title)
        assertEquals("Artist", tags.artist)
        assertEquals("Album", tags.album)
        assertEquals("Album Artist", tags.albumArtist)
        assertEquals(3, tags.trackNumber)
        assertEquals(1, tags.discNumber)
        assertEquals(2021, tags.year)
        assertEquals("Rock", tags.genre)
        assertEquals(-6.51, tags.rgTrackGain!!, 1e-9)
        assertEquals(0.978151, tags.rgTrackPeak!!, 1e-9)
        assertEquals(-3.20, tags.rgAlbumGain!!, 1e-9)
        assertEquals(0.999023, tags.rgAlbumPeak!!, 1e-9)
        assertEquals(89.0, tags.rgReferenceLoudness!!, 1e-9)
        assertEquals(3, tags.ratingStars)
    }

    @Test
    fun v24UsesSyncsafeFrameSizesAndUtf8() {
        val tag =
            Fixtures.Id3.tag(
                listOf(
                    Fixtures.Id3.textFrame("TIT2", "Tëst Song", version = 4, encoding = 3),
                    Fixtures.Id3.textFrame("TDRC", "2021-06-01", version = 4, encoding = 3),
                    Fixtures.Id3.txxxFrame("REPLAYGAIN_TRACK_GAIN", "+2.00 dB", version = 4, encoding = 3),
                ),
                version = 4,
            )

        val tags = parse(tag)

        assertEquals("Tëst Song", tags.title)
        assertEquals(2021, tags.year)
        assertEquals(2.0, tags.rgTrackGain!!, 1e-9)
    }

    @Test
    fun multiplePopmFramesTakeTheMaximum() {
        val tag =
            Fixtures.Id3.tag(
                listOf(
                    Fixtures.Id3.popmFrame("a@noone", 1),
                    Fixtures.Id3.popmFrame("b@noone", 196),
                ),
            )
        assertEquals(4, parse(tag).ratingStars)
    }

    @Test
    fun popmZeroIsUnrated() {
        val tag = Fixtures.Id3.tag(listOf(Fixtures.Id3.popmFrame("a@noone", 0)))
        assertEquals(0, parse(tag).ratingStars)
    }

    @Test
    fun v22IsExplicitlyUnsupported() {
        val header = ByteArray(10)
        "ID3".toByteArray(Charsets.ISO_8859_1).copyInto(header, 0)
        header[3] = 2
        val tags = parse(header)
        assertNull(tags.title)
    }
}
