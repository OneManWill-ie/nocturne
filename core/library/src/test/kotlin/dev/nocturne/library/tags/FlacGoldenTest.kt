package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Test

class FlacGoldenTest {
    @Test
    fun parsesVorbisCommentBlock() {
        val file =
            Fixtures.flac(
                listOf(
                    "TITLE" to "Flac Song",
                    "ARTIST" to "Flac Artist",
                    "ALBUM" to "Flac Album",
                    "ALBUMARTIST" to "Flac Album Artist",
                    "TRACKNUMBER" to "7",
                    "DISCNUMBER" to "2",
                    "DATE" to "2020",
                    "GENRE" to "Jazz",
                    "REPLAYGAIN_TRACK_GAIN" to "-4.25 dB",
                    "REPLAYGAIN_TRACK_PEAK" to "0.812500",
                    "RATING" to "80",
                ),
            )

        val tags = FlacParser.parse(ByteArrayTagSource(file))

        assertEquals("Flac Song", tags.title)
        assertEquals("Flac Artist", tags.artist)
        assertEquals("Flac Album", tags.album)
        assertEquals("Flac Album Artist", tags.albumArtist)
        assertEquals(7, tags.trackNumber)
        assertEquals(2, tags.discNumber)
        assertEquals(2020, tags.year)
        assertEquals("Jazz", tags.genre)
        assertEquals(-4.25, tags.rgTrackGain!!, 1e-9)
        assertEquals(0.8125, tags.rgTrackPeak!!, 1e-9)
        assertEquals(4, tags.ratingStars) // RATING 80 on the 0-100 scale
    }
}
