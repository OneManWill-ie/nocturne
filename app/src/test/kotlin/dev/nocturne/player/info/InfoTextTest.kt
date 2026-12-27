package dev.nocturne.player.info

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class InfoTextTest {
    init {
        Locale.setDefault(Locale.UK)
    }

    @Test
    fun aMomentIsMinutesSecondsAndTenths() {
        assertEquals("0:05.0", InfoText.moment(5.0))
        assertEquals("3:58.4", InfoText.moment(238.44))
        assertEquals("1:00.0", InfoText.moment(59.99))
    }

    @Test
    fun aPictureSaysItsSizeKindAndWhereItIs() {
        assertEquals("500 × 500 JPEG, in the file (45 KB)", InfoText.picture(500, 500, "image/jpeg", 45_594, "in the file"))
        assertEquals("Unreadable picture, in the file (1 KB)", InfoText.picture(-1, -1, null, 12, "in the file"))
    }

    @Test
    fun pitchesAreInKilohertzOnceHighEnough() {
        assertEquals("950 Hz", InfoText.pitch(950.0))
        assertEquals("24 kHz", InfoText.pitch(24_000.0))
        assertEquals("20.5 kHz", InfoText.pitch(20_508.0))
    }

    @Test
    fun gainsCarryTheirSign() {
        assertEquals("+5.00 dB", InfoText.gain(5.0))
        assertEquals("-9.53 dB", InfoText.gain(-9.53))
    }

    @Test
    fun onlyTagsNotShownAboveAreListed() {
        val tags = mapOf("TITLE" to listOf("a"), "MOOD" to listOf("b", "c"), "BPM" to listOf("90"))
        assertEquals(listOf("BPM" to "90", "MOOD" to "b; c"), InfoText.otherTags(tags))
    }

    @Test
    fun aLevelWithoutAUnitHasNoSpaceAfterIt() {
        assertEquals("-7.3", InfoText.level(-7.28, ""))
        assertEquals("-7.28 dBFS", InfoText.level(-7.28, "dBFS", 2))
    }

    @Test
    fun aDescriptionStandsInForAMissingComment() {
        val only = mapOf("DESCRIPTION" to listOf("a"))
        assertEquals("DESCRIPTION", InfoText.commentTag(only))
        assertEquals(emptyList<Pair<String, String>>(), InfoText.otherTags(only))
        val both = mapOf("COMMENT" to listOf("a"), "DESCRIPTION" to listOf("b"))
        assertEquals("COMMENT", InfoText.commentTag(both))
        assertEquals(listOf("DESCRIPTION" to "b"), InfoText.otherTags(both))
    }

    @Test
    fun channelsByName() {
        assertEquals("Mono", InfoText.channels(1))
        assertEquals("Stereo", InfoText.channels(2))
        assertEquals("6 channels", InfoText.channels(6))
    }
}
