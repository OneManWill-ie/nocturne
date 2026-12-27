package dev.nocturne.player.nowplaying

import androidx.media3.common.MimeTypes
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.Resolution
import dev.nocturne.player.files.FileFacts
import dev.nocturne.player.ui.Appearance
import dev.nocturne.player.ui.FlacLine
import dev.nocturne.player.ui.LossyLine
import org.junit.Assert.assertEquals
import org.junit.Test

class InfoLineTest {
    private fun track(name: String) =
        TrackEntity(
            id = 1,
            path = "/music/$name",
            folder = "/music",
            title = name,
            sizeBytes = 30_000_000,
            lastModifiedMs = 0,
            dateScannedMs = 0,
        )

    private val hiRes = FileFacts(Resolution(24, 96_000), 30_000_000)
    private val lossy = FileFacts(null, 5_150_000)

    @Test
    fun aLosslessFileShowsItsResolutionInPlaceOfTheBitrate() {
        assertEquals("FLAC · 24-bit / 96 kHz", formatInfo(track("a.flac"), 200_000, null, hiRes))
    }

    @Test
    fun theBitrateCanBeHadInsteadOrAsWell() {
        val song = track("a.flac")
        val bitrate = Appearance(flacLine = FlacLine.Bitrate)
        val both = Appearance(flacLine = FlacLine.Both)

        assertEquals("FLAC · 1200 kbps", formatInfo(song, 200_000, null, hiRes, appearance = bitrate))
        assertEquals(
            "FLAC · 24-bit / 96 kHz · 1200 kbps",
            formatInfo(song, 200_000, null, hiRes, appearance = both),
        )
    }

    @Test
    fun aLossyFileShowsSampleRateAndBitrate() {
        val stream = StreamFacts(MimeTypes.AUDIO_OPUS, 48_000)

        assertEquals("OPUS · 48 kHz · 206 kbps", formatInfo(track("a.opus"), 200_000, null, lossy, stream))
        assertEquals(
            "OPUS · 206 kbps",
            formatInfo(track("a.opus"), 200_000, null, lossy, stream, Appearance(lossyLine = LossyLine.Bitrate)),
        )
        assertEquals(
            "OPUS · 48 kHz",
            formatInfo(track("a.opus"), 200_000, null, lossy, stream, Appearance(lossyLine = LossyLine.SampleRate)),
        )
    }

    @Test
    fun whatIsNotKnownIsLeftOut() {
        assertEquals("MP3", formatInfo(track("a.mp3"), 0, null, lossy))
        assertEquals("MP3", formatInfo(track("a.mp3"), 200_000, null, null))
    }

    @Test
    fun theCodecIsNamedRatherThanTheExtension() {
        assertEquals("AAC", codecName("/a.m4a", null, lossy))
        assertEquals("ALAC", codecName("/a.m4a", null, hiRes))
        assertEquals("VORBIS", codecName("/a.ogg", MimeTypes.AUDIO_VORBIS, lossy))
        assertEquals("AIFF", codecName("/a.aif", MimeTypes.AUDIO_RAW, hiRes))
        assertEquals("WAV", codecName("/a.wav", MimeTypes.AUDIO_RAW, hiRes))
    }
}
