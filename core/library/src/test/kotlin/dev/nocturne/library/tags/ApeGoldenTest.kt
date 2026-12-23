package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Test

class ApeGoldenTest {
    @Test
    fun parsesApeTagItems() {
        val file =
            Fixtures.ape(
                listOf(
                    "Title" to "Ape Song",
                    "Artist" to "Ape Artist",
                    "Album" to "Ape Album",
                    "Track" to "3/12",
                    "Year" to "2018",
                    "REPLAYGAIN_TRACK_GAIN" to "-2.50 dB",
                    "REPLAYGAIN_TRACK_PEAK" to "0.500000",
                ),
            )

        val tags = ApeParser.parse(ByteArrayTagSource(file))

        assertEquals("Ape Song", tags.title)
        assertEquals("Ape Artist", tags.artist)
        assertEquals("Ape Album", tags.album)
        assertEquals(3, tags.trackNumber)
        assertEquals(2018, tags.year)
        assertEquals(-2.5, tags.rgTrackGain!!, 1e-9)
        assertEquals(0.5, tags.rgTrackPeak!!, 1e-9)
    }
}
