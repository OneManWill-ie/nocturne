package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class LengthsFromFilesTest {
    private fun track(
        id: Long,
        path: String,
        durationMs: Long? = null,
    ) = TrackEntity(
        id = id,
        path = path,
        folder = "",
        title = path,
        durationMs = durationMs,
        sizeBytes = 1,
        lastModifiedMs = 1,
        dateScannedMs = 1,
    )

    @Test
    fun onlyUnmeasuredSongsAreOpenedAndBadLengthsDropped() {
        val tracks = listOf(track(1, "a", 500), track(2, "b"), track(3, "c"), track(4, "d"))
        val asked = mutableListOf<String>()

        val found =
            durationsFromFiles(tracks) { path ->
                asked += path
                mapOf("b" to 1200L, "c" to 0L)[path]
            }

        assertEquals(mapOf(2L to 1200L), found)
        assertEquals(listOf("b", "c", "d"), asked)
    }
}
