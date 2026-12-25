package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentTest {
    @Test
    fun newestFirstKeepsAnAlbumsSongsOfOneDayInOrder() {
        val tracks =
            listOf(
                track("old one", "Old", 1, DAY),
                track("new second", "New", 2, 3 * DAY + 1),
                track("loose", null, null, 2 * DAY),
                track("new first", "New", 1, 3 * DAY + 2),
                track("old late addition", "Old", 2, 4 * DAY),
            )

        assertEquals(
            listOf("old late addition", "new first", "new second", "loose", "old one"),
            newestFirst(tracks).map { it.title },
        )
    }

    private fun track(
        title: String,
        album: String?,
        number: Int?,
        added: Long,
    ) = TrackEntity(
        path = "/m/$title",
        folder = "/m",
        title = title,
        album = album,
        trackNumber = number,
        sizeBytes = 0L,
        lastModifiedMs = added,
        dateScannedMs = 0L,
    )

    private companion object {
        const val DAY = 86_400_000L
    }
}
