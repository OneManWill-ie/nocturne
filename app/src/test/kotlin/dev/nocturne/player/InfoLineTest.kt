package dev.nocturne.player

import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.tags.Resolution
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

    private val hiRes = Resolution(24, 96_000)

    @Test
    fun aFlacShowsItsResolutionInPlaceOfTheBitrate() {
        assertEquals("FLAC · 24-bit / 96 kHz", formatInfo(track("a.flac"), 200_000, null, hiRes))
    }

    @Test
    fun theBitrateCanBeHadInsteadOrAsWell() {
        val song = track("a.flac")
        assertEquals("FLAC · 1200 kbps", formatInfo(song, 200_000, null, hiRes, FlacLine.Bitrate))
        assertEquals("FLAC · 24-bit / 96 kHz · 1200 kbps", formatInfo(song, 200_000, null, hiRes, FlacLine.Both))
    }

    @Test
    fun otherFormatsKeepTheBitrate() {
        assertEquals("OPUS · 1200 kbps", formatInfo(track("a.opus"), 200_000, null))
        assertEquals("MP3", formatInfo(track("a.mp3"), 0, null))
    }
}
