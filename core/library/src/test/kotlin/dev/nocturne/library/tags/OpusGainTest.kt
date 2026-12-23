package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpusGainTest {
    private fun parse(bytes: ByteArray) = OggParser.parse(ByteArrayTagSource(bytes))

    @Test
    fun aHeaderGainIsTheAlbumLevelAndLeavesHeadroom() {
        val tags = parse(Fixtures.oggOpus(listOf("R128_TRACK_GAIN" to "-256"), headerGain = -12 * 256))

        assertEquals(4.0, tags.rgTrackGain!!, 1e-9)
        assertEquals(5.0, tags.rgAlbumGain!!, 1e-9)
        assertEquals(0.251189, tags.rgTrackPeak!!, 1e-6)
        assertEquals(0.251189, tags.rgAlbumPeak!!, 1e-6)
    }

    @Test
    fun withNoHeaderGainThereIsNoAlbumLevelAndNoHeadroom() {
        val tags = parse(Fixtures.oggOpus(listOf("R128_TRACK_GAIN" to "0"), headerGain = 0))

        assertNull(tags.rgAlbumGain)
        assertEquals(1.0, tags.rgTrackPeak!!, 1e-9)
    }

    @Test
    fun aRaisedHeaderGainLeavesNoHeadroom() {
        val tags = parse(Fixtures.oggOpus(listOf("R128_TRACK_GAIN" to "0"), headerGain = 3 * 256))

        assertEquals(1.0, tags.rgTrackPeak!!, 1e-9)
    }

    @Test
    fun anUntaggedOpusFileStaysUntagged() {
        val tags = parse(Fixtures.oggOpus(listOf("TITLE" to "x"), headerGain = -2560))

        assertNull(tags.rgTrackGain)
        assertNull(tags.rgAlbumGain)
    }
}
