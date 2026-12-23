package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class R128Test {
    private fun parse(vararg comments: Pair<String, String>): ParsedTags {
        val builder = VorbisComments.Builder()
        comments.forEach { (key, value) -> builder.apply(key, value) }
        return builder.build()
    }

    @Test
    fun r128GainIsConvertedToTheReplayGainReference() {
        assertEquals(5.0, parse("R128_TRACK_GAIN" to "0").rgTrackGain!!, 1e-9)
        assertEquals(-3.0, parse("R128_TRACK_GAIN" to "-2048").rgTrackGain!!, 1e-9)
        assertEquals(6.0, parse("R128_ALBUM_GAIN" to "+256").rgAlbumGain!!, 1e-9)
    }

    @Test
    fun replayGainTagsWinAndRubbishIsIgnored() {
        val both = parse("R128_TRACK_GAIN" to "0", "REPLAYGAIN_TRACK_GAIN" to "-7.5 dB")
        assertEquals(-7.5, both.rgTrackGain!!, 1e-9)
        assertNull(parse("R128_TRACK_GAIN" to "loud").rgTrackGain)
    }
}
