package dev.nocturne.playback.engine

import dev.nocturne.dsp.gainToDb
import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class LoudnessBookTest {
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
    ) = gainToDb(book.gain(id, previous, next))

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
}
