package dev.nocturne.library.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RatingsTest {
    @Test
    fun popmReadThresholdsAreWmpCompatible() {
        val cases =
            mapOf(
                0 to 0,
                1 to 1,
                31 to 1,
                32 to 2,
                64 to 2,
                95 to 2,
                96 to 3,
                128 to 3,
                159 to 3,
                160 to 4,
                196 to 4,
                223 to 4,
                224 to 5,
                255 to 5,
            )
        for ((byte, stars) in cases) {
            assertEquals("POPM $byte", stars, Ratings.popmToStars(byte))
        }
    }

    @Test
    fun popmWriteValuesRoundTrip() {
        val writeValues = listOf(1, 64, 128, 196, 255)
        for ((index, expected) in writeValues.withIndex()) {
            val stars = index + 1
            assertEquals(expected, Ratings.starsToPopm(stars))
            assertEquals(stars, Ratings.popmToStars(Ratings.starsToPopm(stars)))
        }
        assertEquals(0, Ratings.starsToPopm(0))
    }

    @Test
    fun vorbisScaleSniffing() {
        for (stars in 1..5) {
            assertEquals(stars, Ratings.vorbisToStars(stars)) // 1-5 scale, the user's library
        }
        assertEquals(5, Ratings.vorbisToStars(10)) // 0-10 scale
        assertEquals(3, Ratings.vorbisToStars(6))
        assertEquals(5, Ratings.vorbisToStars(100)) // 0-100 scale
        assertEquals(4, Ratings.vorbisToStars(80))
        assertEquals(0, Ratings.vorbisToStars(0))
    }

    @Test
    fun vorbisWriteRoundTrip() {
        for (stars in 1..5) {
            assertEquals(stars, Ratings.vorbisToStars(Ratings.starsToVorbis(stars)))
        }
    }

    @Test
    fun mp4RoundTrip() {
        assertEquals(3, Ratings.mp4ToStars(60))
        assertEquals(60, Ratings.starsToMp4(3))
        for (stars in 1..5) {
            assertEquals(stars, Ratings.mp4ToStars(Ratings.starsToMp4(stars)))
        }
    }
}

class GainParseTest {
    @Test
    fun parsesDbValues() {
        assertEquals(-6.51, GainParse.parseDb("-6.51 dB")!!, 1e-9)
        assertEquals(2.0, GainParse.parseDb("+2.0dB")!!, 1e-9)
        assertEquals(-3.2, GainParse.parseDb("  -3.2 dB ")!!, 1e-9)
        assertEquals(0.0, GainParse.parseDb("0")!!, 1e-9)
    }

    @Test
    fun rejectsGarbage() {
        assertNull(GainParse.parseDb("abc"))
        assertNull(GainParse.parseDb(""))
        assertNull(GainParse.parseDb(null))
    }

    @Test
    fun parsesPeakValues() {
        assertEquals(0.978151, GainParse.parsePeak("0.978151")!!, 1e-9)
        assertEquals(1.05, GainParse.parsePeak("1.05")!!, 1e-9)
        assertNull(GainParse.parsePeak("x"))
    }
}
