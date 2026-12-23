package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class LengthsTest {
    private fun track(
        id: Long,
        durationMs: Long? = null,
    ) = TrackEntity(
        id = id,
        path = "/m/$id.mp3",
        folder = "/m",
        title = "$id",
        durationMs = durationMs,
        sizeBytes = 1,
        lastModifiedMs = 0,
        dateScannedMs = 0,
    )

    @Test
    fun onlyMissingLengthsThatAreKnownAreFilled() {
        val tracks = listOf(track(1), track(2, durationMs = 5), track(3), track(4))
        val known = mapOf("/m/1.mp3" to 100L, "/m/2.mp3" to 200L, "/m/4.mp3" to 0L)
        assertEquals(mapOf(1L to 100L), durationsToFill(tracks, known))
    }
}
