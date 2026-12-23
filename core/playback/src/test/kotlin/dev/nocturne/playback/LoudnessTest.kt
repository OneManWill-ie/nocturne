package dev.nocturne.playback

import dev.nocturne.dsp.gainToDb
import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoudnessTest {
    private fun track(
        id: Long,
        album: String,
    ) = TrackEntity(
        id = id,
        path = "/music/$album/$id.opus",
        folder = "/music/$album",
        title = "$id",
        album = album,
        rgTrackGain = -3.0,
        rgAlbumGain = -9.0,
        sizeBytes = 1,
        lastModifiedMs = 0,
        dateScannedMs = 0,
    )

    private val book = LoudnessBook().apply { update(listOf(track(1, "a"), track(2, "a"), track(3, "b"))) }

    private fun db(
        id: String?,
        previous: String? = null,
        next: String? = null,
    ) = gainToDb(book.gain(LoudnessStream(0, id, previous, next)))

    @Test
    fun albumGainAppliesOnlyBesideTheSameAlbum() {
        assertEquals(-9.0, db("1", next = "2"), 1e-4)
        assertEquals(-9.0, db("2", previous = "1", next = "3"), 1e-4)
        assertEquals(-3.0, db("3", previous = "2"), 1e-4)
        assertEquals(-3.0, db("1", next = "3"), 1e-4)
    }

    @Test
    fun anUnknownTrackIsLeftAlone() {
        assertEquals(0.0, db("99"), 1e-4)
        assertEquals(0.0, db(null), 1e-4)
    }

    @Test
    fun eachMomentBelongsToTheLatestTrackStartedByThen() {
        val streams = LoudnessStreams()
        assertNull(streams.at(0))
        streams.add(LoudnessStream(100, "a", null, null))
        streams.add(LoudnessStream(200, "b", null, null))
        assertEquals("a", streams.at(199)?.id)
        assertEquals("b", streams.at(200)?.id)
        // A new queue restarts the clock below what was there before.
        streams.add(LoudnessStream(150, "c", null, null))
        assertEquals("c", streams.at(500)?.id)
    }
}
