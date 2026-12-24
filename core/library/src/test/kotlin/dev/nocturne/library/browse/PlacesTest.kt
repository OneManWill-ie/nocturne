package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.playlist.PlaylistLine
import org.junit.Assert.assertEquals
import org.junit.Test

class PlacesTest {
    private fun track(id: Long) =
        TrackEntity(
            id = id,
            path = "/$id",
            folder = "/",
            title = "$id",
            sizeBytes = 0,
            lastModifiedMs = 0,
            dateScannedMs = 0,
        )

    private fun list(
        name: String,
        vararg ids: Long?,
    ): TrackGroup {
        val lines = ids.map { id -> PlaylistLine("/$id", id?.let(::track)) }
        return TrackGroup(name, name, "", lines.mapNotNull { it.track }, lines)
    }

    @Test
    fun saysWhichListsHoldTheSongAndWhere() {
        val first = list("first", 1, null, 2, 3)
        val second = list("second", 4)
        val third = list("third", 3, 3)

        assertEquals(listOf(Place(first, 3), Place(third, 0)), placesOf(3, listOf(first, second, third)))
    }

    @Test
    fun aSongInNoneHasNoPlaces() {
        assertEquals(emptyList<Place>(), placesOf(9, listOf(list("only", 1))))
    }
}
