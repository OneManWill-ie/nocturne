package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Test

class OggGoldenTest {
    @Test
    fun parsesOpusTagsCommentPacket() {
        val file =
            Fixtures.oggOpus(
                listOf(
                    "TITLE" to "Opus Song",
                    "ARTIST" to "Opus Artist",
                    "ALBUM" to "Opus Album",
                    "TRACKNUMBER" to "2",
                    "REPLAYGAIN_TRACK_GAIN" to "-1.50 dB",
                    // RATING 10 on the 0-10 scale -> 5 stars
                    "RATING" to "10",
                ),
            )

        val tags = OggParser.parse(ByteArrayTagSource(file))

        assertEquals("Opus Song", tags.title)
        assertEquals("Opus Artist", tags.artist)
        assertEquals("Opus Album", tags.album)
        assertEquals(2, tags.trackNumber)
        assertEquals(-1.5, tags.rgTrackGain!!, 1e-9)
        assertEquals(5, tags.ratingStars)
    }
}
