package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Test

class Mp4GoldenTest {
    @Test
    fun parsesIlstAtomsIncludingFreeformReplayGainAndRating() {
        val file =
            Fixtures.Mp4.file(
                listOf(
                    Fixtures.Mp4.textItem("\u00A9nam", "MP4 Song"),
                    Fixtures.Mp4.textItem("\u00A9ART", "MP4 Artist"),
                    Fixtures.Mp4.textItem("\u00A9alb", "MP4 Album"),
                    Fixtures.Mp4.textItem("aART", "MP4 Album Artist"),
                    Fixtures.Mp4.textItem("\u00A9day", "2019"),
                    Fixtures.Mp4.textItem("\u00A9gen", "Pop"),
                    Fixtures.Mp4.trkn(track = 5, total = 11),
                    Fixtures.Mp4.disk(disc = 1, total = 2),
                    Fixtures.Mp4.rating(60),
                    Fixtures.Mp4.freeform("REPLAYGAIN_TRACK_GAIN", "-6.51 dB"),
                    Fixtures.Mp4.freeform("REPLAYGAIN_TRACK_PEAK", "0.978151"),
                ),
            )

        val tags = Mp4Parser.parse(ByteArrayTagSource(file))

        assertEquals("MP4 Song", tags.title)
        assertEquals("MP4 Artist", tags.artist)
        assertEquals("MP4 Album", tags.album)
        assertEquals("MP4 Album Artist", tags.albumArtist)
        assertEquals(2019, tags.year)
        assertEquals("Pop", tags.genre)
        assertEquals(5, tags.trackNumber)
        assertEquals(1, tags.discNumber)
        assertEquals(3, tags.ratingStars) // rtng 60 on the 0-100 scale
        assertEquals(-6.51, tags.rgTrackGain!!, 1e-9)
        assertEquals(0.978151, tags.rgTrackPeak!!, 1e-9)
    }
}
