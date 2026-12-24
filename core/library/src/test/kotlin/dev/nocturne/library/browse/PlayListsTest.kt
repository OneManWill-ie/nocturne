package dev.nocturne.library.browse

import dev.nocturne.library.db.PlayEntity
import dev.nocturne.library.db.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayListsTest {
    private val tracks =
        listOf("a", "b", "c").mapIndexed { i, name ->
            TrackEntity(
                id = i + 1L,
                path = "/m/$name",
                folder = "/m",
                title = name,
                sizeBytes = 1,
                lastModifiedMs = 0,
                dateScannedMs = 0,
            )
        }
    private val plays =
        listOf(
            PlayEntity("/m/a", count = 5, lastPlayedMs = 10),
            PlayEntity("/m/b", count = 2, lastPlayedMs = 30),
            PlayEntity("/m/c", count = 2, lastPlayedMs = 20),
            PlayEntity("/m/gone", count = 9, lastPlayedMs = 40),
        )

    @Test
    fun ordersByWhenAndByHowOften() {
        val lists = playLists(tracks, plays)

        assertEquals(listOf("Recently played", "Most played"), lists.map { it.name })
        assertEquals(listOf("b", "c", "a"), lists[0].tracks.map { it.title })
        assertEquals(listOf("a", "b", "c"), lists[1].tracks.map { it.title })
    }

    @Test
    fun followsTheChoices() {
        val lists = playLists(tracks, plays, PlayListChoice(recent = false, length = 2))

        assertEquals(listOf("Most played"), lists.map { it.name })
        assertEquals(listOf("a", "b"), lists.single().tracks.map { it.title })
        assertEquals(emptyList<TrackGroup>(), playLists(tracks, emptyList()))
    }
}
